package net.democracycraft.homelandSecurity.internal.gameplay.engine.target;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.EmergencyTargetingConfig;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * Resolves the murder investigation whose corpse is closest to the player's view ray.
 * <p>
 * This is location-based because corpses in this project are packet/NPC-backed, not Bukkit entities.
 */
public final class CorpseTargetResolver {

    private static final double EPSILON = 1.0E-9;

    private final HomelandSecurity plugin;
    private final double maxDistance;
    private final double corpseRadius;

    public CorpseTargetResolver(@NotNull HomelandSecurity plugin) {
        this(plugin, plugin.getEmergencyTargetingConfig());
    }

    public CorpseTargetResolver(@NotNull HomelandSecurity plugin, @NotNull EmergencyTargetingConfig config) {
        this(plugin, config.getMaxDistance(), config.getCorpseRadius());
    }

    public CorpseTargetResolver(
            @NotNull HomelandSecurity plugin,
            double maxDistance,
            double corpseRadius
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        if (maxDistance <= 0.0D) throw new IllegalArgumentException("maxDistance must be positive");
        if (corpseRadius <= 0.0D) throw new IllegalArgumentException("corpseRadius must be positive");
        this.maxDistance = maxDistance;
        this.corpseRadius = corpseRadius;
    }

    public @NotNull Optional<MurderInvestigation> resolve(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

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

        for (
                MurderInvestigation investigation : plugin
                .getInvestigationManager()
                .getInvestigationsByType(
                        MurderInvestigation.class)
        ) {
            Corpse<?> corpse = investigation.getCorpse();
            Location corpseLocation = corpse.getLocation();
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


