package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.region;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.movement.AbstractMovementListener;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerEnterRegionEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerExitRegionEvent;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class RegionAsyncStatusListener extends AbstractMovementListener {

    private final @NotNull HomelandSecurity plugin;

    public RegionAsyncStatusListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    protected void handleMovement(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @Nullable Vector oldPosition,
            @NotNull Vector newPosition
    ) {
        if (!plugin.isPoliceRegionManagerReady()){
            StyledLog.warn(plugin.getComponentLogger(), "Debug-Region", "Police region manager not ready");
            return;
        }

        // Only regions of the world the player is actually in: coordinate-only comparison fired
        // enter/exit events for coincident coordinates in other worlds.
        for (Region region : uniqueRegionsInWorld(worldId).values()) {

            boolean isNowInside = plugin.getPoliceRegionManager().isInsideRegion(newPosition, region);
            boolean wasInside = oldPosition != null && plugin.getPoliceRegionManager().isInsideRegion(oldPosition, region);

            if (isNowInside == wasInside) {
                continue;
            }

            fireTransition(playerId, region, isNowInside);
        }
    }

    @Override
    protected void handleWorldChange(
            @NotNull UUID playerId,
            @NotNull UUID oldWorldId,
            @NotNull Vector lastPositionInOldWorld
    ) {
        if (!plugin.isPoliceRegionManagerReady()) {
            return;
        }

        // Leaving a world exits every region the player occupied there; the new world's entries
        // fire from the regular movement path (old position reads as null there).
        for (Region region : uniqueRegionsInWorld(oldWorldId).values()) {
            if (plugin.getPoliceRegionManager().isInsideRegion(lastPositionInOldWorld, region)) {
                fireTransition(playerId, region, false);
            }
        }
    }

    /**
     * Collects the police regions of one world, deduplicated by identifier.
     * <p>
     * getAllPoliceRegions() is keyed by flag type, and a region carrying several police flags
     * (solitary confinement and processing rooms hold their state flag and their jail-binding
     * string flag) appears under every matching key - each physical region must fire exactly one
     * enter/exit event per transition.
     */
    private @NotNull Map<String, Region> uniqueRegionsInWorld(@NotNull UUID worldId) {
        Map<String, Region> uniqueRegions = new HashMap<>();
        plugin.getPoliceRegionManager().getAllPoliceRegions().forEach((type, regions) -> {
            for (Region region : regions) {
                if (region.getWorldUniqueIdentifier().equals(worldId)) {
                    uniqueRegions.putIfAbsent(region.getIdentifier(), region);
                }
            }
        });
        return uniqueRegions;
    }

    private void fireTransition(@NotNull UUID playerId, @NotNull Region region, boolean entered) {
        new BukkitRunnable() {
            @Override
            public void run() {
                var player = plugin.getServer().getPlayer(playerId);
                if (player == null) {
                    StyledLog.warn(plugin.getComponentLogger(), "Debug-Region", "null player");
                    return;
                }

                if (entered) {
                    new PlayerEnterRegionEvent(region, player).callEvent();
                } else {
                    new PlayerExitRegionEvent(region, player).callEvent();
                }
            }
        }.runTask(plugin);
    }
}
