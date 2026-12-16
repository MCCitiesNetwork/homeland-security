package com.minecraftcitiesnetwork.homelandsecurity.region;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import java.util.function.BooleanSupplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.logging.Logger;

public final class RegionAsyncStatusListener extends AbstractMovementListener {

    private final @NotNull BooleanSupplier isPoliceRegionManagerReady;
    private final @NotNull Supplier<PoliceRegionManager> policeRegionManager;
    /** Each crossing is fired once the server's own position agrees: what listens reads that, not the packet. */
    private final @NotNull ServerAgreedTransitions<Region> transitions;

    public RegionAsyncStatusListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull BooleanSupplier isPoliceRegionManagerReady,
            @NotNull Supplier<PoliceRegionManager> policeRegionManager, @NotNull EventPublisher events) {
        this.isPoliceRegionManagerReady = isPoliceRegionManagerReady;
        this.policeRegionManager = policeRegionManager;
        this.transitions = new ServerAgreedTransitions<>(plugin, logger, this::trackServerPosition, Region::identifier,
                (player, region) -> player.getWorld().getUID().equals(region.worldUniqueIdentifier())
                        && policeRegionManager.get().isInsideRegion(Positions.of(player).toVector(), region),
                (player, region, entered) -> events.publish(entered
                        ? new PlayerEnterRegionEvent(region, player)
                        : new PlayerExitRegionEvent(region, player)));
    }

    @Override
    protected void handleMovement(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @NotNull Vector oldPosition,
            @NotNull Vector newPosition
    ) {
        transitions(playerId, worldId, newPosition, region -> policeRegionManager.get().isInsideRegion(oldPosition, region));
    }

    @Override
    protected void handleFirstPosition(@NotNull UUID playerId, @NotNull UUID worldId, @NotNull Vector newPosition) {
        transitions(playerId, worldId, newPosition, _ -> false);
    }

    private void transitions(
            @NotNull UUID playerId,
            @NotNull UUID worldId,
            @NotNull Vector newPosition,
            @NotNull Predicate<Region> wasInsideBefore
    ) {
        if (!isPoliceRegionManagerReady.getAsBoolean()) {
            return;
        }

        // Only regions of the world the player is actually in: coordinate-only comparison fired
        // enter/exit events for coincident coordinates in other worlds.
        for (Region region : uniqueRegionsInWorld(worldId).values()) {

            boolean isNowInside = policeRegionManager.get().isInsideRegion(newPosition, region);
            boolean wasInside = wasInsideBefore.test(region);

            if (isNowInside == wasInside) {
                continue;
            }

            transitions.seen(playerId, region, isNowInside);
        }
    }

    @Override
    protected void handleWorldChange(
            @NotNull UUID playerId,
            @NotNull UUID oldWorldId,
            @NotNull Vector lastPositionInOldWorld
    ) {
        // Leaving a world exits every region the player occupied there; the new world's entries
        // fire from the regular movement path (old position reads as null there).
        if (isPoliceRegionManagerReady.getAsBoolean()) {
            for (Region region : uniqueRegionsInWorld(oldWorldId).values()) {
                if (policeRegionManager.get().isInsideRegion(lastPositionInOldWorld, region)) {
                    transitions.seen(playerId, region, false);
                }
            }
        }
        // After the exits, so an exit already acted on is not acted on again.
        transitions.startedAfresh(playerId);
    }

    @Override
    protected void handleDisconnect(@NotNull UUID playerId) {
        transitions.left(playerId);
    }

    /**
     * Collects the police regions of one world, deduplicated by identifier.
     * <p>
     * allPoliceRegions() is keyed by flag type, and a region carrying several police flags
     * (solitary confinement and processing rooms hold their state flag and their jail-binding
     * string flag) appears under every matching key - each physical region must fire exactly one
     * enter/exit event per transition.
     */
    private @NotNull Map<String, Region> uniqueRegionsInWorld(@NotNull UUID worldId) {
        Map<String, Region> uniqueRegions = new HashMap<>();
        policeRegionManager.get().allPoliceRegions().forEach((_, regions) -> {
            for (Region region : regions) {
                if (region.worldUniqueIdentifier().equals(worldId)) {
                    uniqueRegions.putIfAbsent(region.identifier(), region);
                }
            }
        });
        return uniqueRegions;
    }
}
