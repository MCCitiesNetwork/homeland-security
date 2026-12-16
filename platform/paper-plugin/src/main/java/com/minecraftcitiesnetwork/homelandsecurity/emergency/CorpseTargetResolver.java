package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Resolves the murder investigation whose corpse is closest to the player's view ray.
 * <p>
 * This is location-based because corpses in this project are packet/NPC-backed, not Bukkit entities.
 * The cases and the targeting settings are read on each call, so a {@code /hs reload} that changes
 * {@code max-distance} or {@code corpse-radius} is used by the next {@code /911}.
 */
public final class CorpseTargetResolver {

    private static final double EPSILON = 1.0E-9;

    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull Supplier<EmergencyTargetingSettings> config;

    public CorpseTargetResolver(@NotNull Supplier<InvestigationManager> investigationManager,
                                @NotNull Supplier<EmergencyTargetingSettings> config) {
        this.investigationManager = investigationManager;
        this.config = config;
    }

    public @NotNull Optional<MurderInvestigation> resolve(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

        EmergencyTargetingSettings targeting = config.get();
        double maxDistance = targeting.maxDistance();
        double corpseRadius = targeting.corpseRadius();
        if (maxDistance <= 0.0D) throw new IllegalArgumentException("maxDistance must be positive");
        if (corpseRadius <= 0.0D) throw new IllegalArgumentException("corpseRadius must be positive");

        Location eyeLocation = player.getEyeLocation();
        if (eyeLocation.getWorld() == null) {
            return Optional.empty();
        }

        Vector origin = eyeLocation.toVector();
        Vector direction = eyeLocation.getDirection();
        if (direction.lengthSquared() == 0.0D) {
            return Optional.empty();
        }
        direction.normalize();

        MurderInvestigation bestInvestigation = null;
        double bestPerpendicularDistanceSq = Double.MAX_VALUE;
        double bestForwardDistance = Double.MAX_VALUE;

        for (MurderInvestigation investigation : investigationManager.get().getInvestigationsByType(MurderInvestigation.class)) {
            Corpse<?> corpse = investigation.corpse();
            Location corpseLocation = corpse.location();
            if (!isTargetableCorpseLocation(eyeLocation, corpseLocation)) {
                continue;
            }

            Vector toCorpse = corpseLocation.toVector().subtract(origin);
            double forwardDistance = toCorpse.dot(direction);
            if (forwardDistance < 0.0D || forwardDistance > maxDistance) {
                continue;
            }

            Vector closestPointOnRay = origin
                    .clone()
                    .add(
                            direction
                                    .clone()
                                    .multiply(forwardDistance)
                    );
            double perpendicularDistanceSq = corpseLocation
                    .toVector()
                    .distanceSquared(
                            closestPointOnRay
                    );
            if (perpendicularDistanceSq > corpseRadius * corpseRadius) {
                continue;
            }

            if (bestInvestigation == null
                    || perpendicularDistanceSq < bestPerpendicularDistanceSq - EPSILON
                    || (Math.abs(perpendicularDistanceSq - bestPerpendicularDistanceSq) <= EPSILON
                    && forwardDistance < bestForwardDistance)) {
                bestInvestigation = investigation;
                bestPerpendicularDistanceSq = perpendicularDistanceSq;
                bestForwardDistance = forwardDistance;
            }
        }

        return Optional.ofNullable(bestInvestigation);
    }

    private boolean isTargetableCorpseLocation(@NotNull Location eyeLocation, @NotNull Location corpseLocation) {
        if (corpseLocation.getWorld() == null) {
            return false;
        }
        return corpseLocation
                .getWorld()
                .equals(
                        eyeLocation.getWorld()
                );
    }
}


