package net.democracycraft.homelandSecurity.internal.service;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.gameplay.region.RegionImp;
import org.bukkit.util.Vector;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.*;

/**
 * WorldGuard-backed service to resolve regions without maintaining an internal cache.
 *<p></p>
 * Design:
 * - Every call adapts the Bukkit world to WorldEdit and pulls the current regions from WorldGuard's RegionManager.
 * - This avoids cache invalidation complexity because regions can change frequently at runtime.
 */
public class RegionServiceImp implements RegionService {

    private final RegionContainer regionContainer;

    public RegionServiceImp() {
        this.regionContainer = WorldGuard.getInstance().getPlatform().getRegionContainer();
    }

    /**
     * Returns regions in the given world that contain the provided block.
     * Data is fetched live from WorldGuard on each call.
     * <p>
     * Containment is decided by the original WorldGuard region, never by the bounding box: for a
     * non-cuboid region the box is only the rectangular envelope of the selection, and a point
     * inside the box can be well outside the region. The box serves as a cheap pre-filter.
     *
     * @param block       the block to check (not null)
     * @return a list of regions containing the block (never null)
     */
    @Override
    public @NotNull List<Region> getRegionsAt(@NotNull Block block) {
        Objects.requireNonNull(block, "block");
        Vector pos = block.getLocation().toVector();

        return getRegionsIn(block.getWorld()).stream()
                .filter(region -> containsInclusive(region.getBoundingBox(), pos))
                .filter(region -> region.getWorldGuardRegion().contains(block.getX(), block.getY(), block.getZ()))
                .toList();
    }

    private boolean containsInclusive(@NotNull BoundingBox box, @NotNull Vector pos) {
        double x = pos.getX(), y = pos.getY(), z = pos.getZ();
        return x >= box.getMinX() && x <= box.getMaxX()
                && y >= box.getMinY() && y <= box.getMaxY()
                && z >= box.getMinZ() && z <= box.getMaxZ();
    }


    /**
     * Returns all regions in the given world. This method queries WorldGuard's RegionManager
     * directly on each call and does not use an internal cache.
     *
     * @param world the Bukkit world (not null)
     * @return a list of regions in the world (never null)
     */
    @Override
    public @NotNull List<Region> getRegionsIn(@NotNull World world) {
        Objects.requireNonNull(world, "world");

        com.sk89q.worldedit.world.World weWorld = BukkitAdapter.adapt(world);
        RegionManager manager = regionContainer.get(weWorld);
        if (manager == null) {
            return List.of();
        }

        List<Region> regions = new ArrayList<>(manager.getRegions().size());
        for (Map.Entry<String, ProtectedRegion> entry : manager.getRegions().entrySet()) {

            regions.add(
                    buildRegion(
                            entry.getValue().getId(),
                            entry.getValue(),
                            world
                    )
            );
        }
        return regions;
    }

    @Override
    @Nullable
    public Region getRegionById(@NotNull String id, @NotNull World world) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(world, "world");

        List<Region> regions = getRegionsIn(world);

        return regions.stream().filter(region -> region.getIdentifier().equals(id)).toList().getFirst();
    }

    private @Nullable ProtectedRegion getProtectedRegionById(@NotNull String id, @NotNull World world) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(world, "world");

        com.sk89q.worldedit.world.World weWorld = BukkitAdapter.adapt(world);
        RegionManager manager = regionContainer.get(weWorld);
        if (manager == null) {
            return null;
        }
        return manager.getRegion(id);
    }

    @Override
    public @NotNull Map<Flag<?>, Object> getFlags(@NotNull String id, @NotNull World world) {
        var protectedRegion = getProtectedRegionById(id, world);
        if (protectedRegion == null) {
            return Collections.emptyMap();
        }

        var flags = protectedRegion.getFlags();
        if (flags == null) {
            return Collections.emptyMap();
        }

        return flags;
    }

    public <FlagType extends Flag<ValueType>, ValueType> @Nullable ValueType getFlagValue(@NotNull String id, @NotNull World world, @NotNull FlagType flag) {
        ProtectedRegion region = getProtectedRegionById(id, world);
        if (region == null) return null;

        return region.getFlag(flag);
    }

    public <FlagType extends Flag<ValueType>, ValueType> @Nullable ValueType getFlagValue(@NotNull ProtectedRegion protectedRegion, @NotNull FlagType flag) {
        return protectedRegion.getFlag(flag);
    }

    @Contract("_, _, _ -> new")
    private @NonNull Region buildRegion(@NotNull String id, @NotNull ProtectedRegion protectedRegion, @NotNull World world) {
        var ownerSet = new LinkedHashSet<UUID>();
        var memberSet = new LinkedHashSet<UUID>();
        ProtectedRegion cursor = protectedRegion;

        while (cursor != null) {
            ownerSet.addAll(cursor.getOwners().getPlayerDomain().getUniqueIds());
            memberSet.addAll(cursor.getMembers().getPlayerDomain().getUniqueIds());
            cursor = cursor.getParent();
        }
        int priority = protectedRegion.getPriority();
        BoundingBox box = getBoundingBox(protectedRegion);

        Location teleportLocation = getFlagValue(protectedRegion, Flags.TELE_LOC);
        org.bukkit.Location bukkitTeleportLocation = null;
        if(teleportLocation != null) {
            bukkitTeleportLocation = BukkitAdapter.adapt(teleportLocation);
        }


        return new RegionImp(
                box,
                id,
                new ArrayList<>(memberSet),
                new ArrayList<>(ownerSet),
                world.getUID(),
                bukkitTeleportLocation, // safe to pass null
                protectedRegion, // original WorldGuard region
                priority
        );
    }

    private @NotNull BoundingBox getBoundingBox(@NotNull ProtectedRegion region) {
        Objects.requireNonNull(region, "region");
        BlockVector3 min = region.getMinimumPoint();
        BlockVector3 max = region.getMaximumPoint();

        return new BoundingBox(
                min.x(), min.y(), min.z(),
                max.x(), max.y(), max.z()
        );
    }
}