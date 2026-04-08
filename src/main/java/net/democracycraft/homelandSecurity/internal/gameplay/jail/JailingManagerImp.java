package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailResult;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of {@link JailingManager} that uses {@link PoliceRegionManager}
 * to find jail regions and teleport players to them.
 */
public class JailingManagerImp implements JailingManager {

    private final PoliceRegionManager policeRegionManager;
    private final RegionService regionService;

    public JailingManagerImp(
            @NotNull PoliceRegionManager policeRegionManager,
            @NotNull RegionService regionService
    ) {
        this.policeRegionManager = Objects.requireNonNull(policeRegionManager, "policeRegionManager");
        this.regionService = Objects.requireNonNull(regionService, "regionService");
    }

    @Override
    public @NotNull JailResult jailPlayer(@NotNull Player player, @NotNull PoliceRegionType type) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(type, "type");

        if (!player.isOnline()) {
            return JailResult.playerOffline();
        }

        Optional<Region> regionOpt = findAvailableJailRegion(type);
        return regionOpt.map(region -> jailPlayer(player, region)).orElseGet(JailResult::noRegionsAvailable);

    }

    @Override
    public @NotNull JailResult jailPlayer(@NotNull Player player, @NotNull Region region) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(region, "region");

        if (!player.isOnline()) {
            return JailResult.playerOffline();
        }

        Optional<Location> teleportLocation = region.getTeleportFlagLocation();
        if (teleportLocation.isEmpty()) {
            return JailResult.noTeleportLocation();
        }

        player.teleport(teleportLocation.get());
        return JailResult.success(region);
    }

    @Override
    public @NotNull JailResult jailPlayerInWorld(@NotNull Player player, @NotNull PoliceRegionType type, @NotNull World world) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        if (!player.isOnline()) {
            return JailResult.playerOffline();
        }

        Optional<Region> regionOpt = findAvailableJailRegion(type, world);
        return regionOpt.map(region -> jailPlayer(player, region)).orElseGet(JailResult::noRegionsAvailable);

    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceRegionType type) {
        Objects.requireNonNull(type, "type");

        Collection<Region> regions = policeRegionManager.getPoliceRegions(type);
        return regions.stream()
                .filter(region -> region.getTeleportFlagLocation().isPresent())
                .findFirst();
    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceRegionType type, @NotNull World world) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Collection<Region> regions = policeRegionManager.getPoliceRegions(type, world);
        return regions.stream()
                .filter(region -> region.getTeleportFlagLocation().isPresent())
                .findFirst();
    }

    @Override
    public boolean isInJailRegion(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return getCurrentJailType(player).isPresent();
    }

    @Override
    public @NotNull Optional<PoliceRegionType> getCurrentJailType(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

        Location location = player.getLocation();
        var regionsAtPlayer = regionService.getRegionsAt(location.getBlock());

        for (Region region : regionsAtPlayer) {
            for (PoliceRegionType type : PoliceRegionType.values()) {
                if (policeRegionManager.isPoliceRegion(region, type)) {
                    return Optional.of(type);
                }
            }
        }

        return Optional.empty();
    }
}
