package com.minecraftcitiesnetwork.homelandsecurity.region;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.Location;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * WorldGuard-backed service to resolve regions without maintaining an internal cache.
 *<p></p>
 * Design:
 * - Every call adapts the Bukkit world to WorldEdit and pulls the current regions from WorldGuard's RegionManager.
 * - This avoids cache invalidation complexity because regions can change frequently at runtime.
 */
public class RegionServiceImp implements RegionService {

    private final @NotNull RegionContainer regionContainer;

    public RegionServiceImp() {
        this.regionContainer = WorldGuard.getInstance().getPlatform().getRegionContainer();
    }

    /**
     * Returns regions in the given world that contain the provided block.
     * Data is fetched live from WorldGuard on each call.
     * <p>
     * Asks WorldGuard's spatial index, so only the regions at the block are built.
     * {@link RegionQuery.QueryOption#NONE} matters: the default query also returns each match's
     * parents, which need not contain the block at all.
     *
     * @param block       the block to check (not null)
     * @return a list of regions containing the block (never null)
     */
    @Override
    public @NotNull List<Region> getRegionsAt(@NotNull Block block) {
        Objects.requireNonNull(block, "block");

        World world = block.getWorld();
        RegionManager manager = regionContainer.get(BukkitAdapter.adapt(world));
        if (manager == null) {
            return List.of();
        }

        BlockVector3 position = BlockVector3.at(block.getX(), block.getY(), block.getZ());
        List<Region> regions = new ArrayList<>();
        for (ProtectedRegion region : manager.getApplicableRegions(position, RegionQuery.QueryOption.NONE)) {
            regions.add(buildRegion(region.getId(), region, world));
        }
        return regions;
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

        RegionManager manager = regionContainer.get(BukkitAdapter.adapt(world));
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
    public @NotNull Optional<Region> getRegionById(@NotNull String id, @NotNull World world) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(world, "world");

        List<Region> regions = getRegionsIn(world);

        return regions.stream().filter(region -> region.identifier().equals(id)).findFirst();
    }

    private @NotNull Optional<ProtectedRegion> getProtectedRegionById(@NotNull String id, @NotNull World world) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(world, "world");

        return Optional.ofNullable(regionContainer.get(BukkitAdapter.adapt(world)))
                .map(manager -> manager.getRegion(id));
    }

    @Override
    public @NotNull Map<Flag<?>, Object> getFlags(@NotNull String id, @NotNull World world) {
        return getProtectedRegionById(id, world)
                .map(ProtectedRegion::getFlags)
                .orElse(Collections.emptyMap());
    }

    public <FlagType extends Flag<ValueType>, ValueType> @NotNull Optional<ValueType> getFlagValue(
            @NotNull String id, @NotNull World world, @NotNull FlagType flag) {
        return getProtectedRegionById(id, world).map(region -> region.getFlag(flag));
    }

    public <FlagType extends Flag<ValueType>, ValueType> @NotNull Optional<ValueType> getFlagValue(
            @NotNull ProtectedRegion protectedRegion, @NotNull FlagType flag) {
        return Optional.ofNullable(protectedRegion.getFlag(flag));
    }

    @Contract("_, _, _ -> new")
    private @NotNull Region buildRegion(@NotNull String id, @NotNull ProtectedRegion protectedRegion, @NotNull World world) {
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

        Optional<Location> teleportLocation = getFlagValue(protectedRegion, Flags.TELE_LOC);


        ArrayList<UUID> members = new ArrayList<>(memberSet);
        ArrayList<UUID> owners = new ArrayList<>(ownerSet);
        // original WorldGuard region is handed over as it is
        return teleportLocation
                .map(BukkitAdapter::adapt)
                .map(teleport -> new RegionImp(box, id, members, owners, world.getUID(), teleport, protectedRegion, priority))
                .orElseGet(() -> new RegionImp(box, id, members, owners, world.getUID(), protectedRegion, priority));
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