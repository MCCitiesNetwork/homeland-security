package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Who a shot that hit nobody was aimed at.
 * <p>
 * Judged on where the bullet went, not on where it stopped. The old rule credited a miss to anyone
 * within six blocks of the impact point, so a shot fired into a wall beside a friend credited the
 * friend, and a bullet that missed a head by a hand's width and stopped thirty blocks on credited
 * nobody. This rule projects every player onto the segment from muzzle to end and keeps those the
 * path passed close to, ahead of the shooter, before the bullet stopped:
 * <ul>
 *   <li>a player behind the muzzle projects to a negative distance and is rejected;</li>
 *   <li>a player at the shooter's side projects to within the muzzle exclusion and is rejected;</li>
 *   <li>a player beyond the end had something between them and the shooter - the bullet stopped
 *       first - and is rejected;</li>
 *   <li>a player further from the path than the near-miss radius was not shot at.</li>
 * </ul>
 * Distance is measured from the path to the player's hitbox, so a bullet that would have gone
 * through them scores zero and one that skimmed over their head scores the gap.
 * <p>
 * Pure arithmetic over a {@link PlayerSnapshot}: a dot product and a few subtractions per player,
 * no entity access, no block ray trace. Safe to call from any thread with any snapshot.
 */
public final class ShotIntent {

    /** Half the width of a player's hitbox. */
    static final double HALF_WIDTH = 0.3D;
    /** A standing player's hitbox height. */
    static final double HEIGHT = 1.8D;

    private ShotIntent() {
    }

    /**
     * Every player the shot passed close to, nearest to the path first. Usually empty, sometimes
     * one, rarely more - a burst into a crowd.
     */
    public static @NotNull List<NearMiss> candidates(@NotNull ShotSegment shot, @NotNull PlayerSnapshot players,
                                                     @NotNull ShotIntentRule rule) {
        double dx = shot.endX() - shot.originX();
        double dy = shot.endY() - shot.originY();
        double dz = shot.endZ() - shot.originZ();
        double lengthSquared = dx * dx + dy * dy + dz * dz;
        if (lengthSquared == 0.0D) return List.of();
        double length = Math.sqrt(lengthSquared);

        // Reject on the cheap tests first. The body-centre projection is one dot product; only a
        // player who survives it pays for the hitbox distance.
        double radius = rule.nearMissRadius();
        double coarseRadius = radius + HALF_WIDTH + HEIGHT * 0.5D;
        double coarseRadiusSquared = coarseRadius * coarseRadius;

        // Made on the first near miss: most shots pass nobody, and this runs for every one.
        List<NearMiss> found = List.of();
        for (int i = 0, n = players.size(); i < n; i++) {
            UUID id = players.id(i);
            if (id.equals(shot.shooter()) || !players.world(i).equals(shot.world())) continue;

            double feetX = players.x(i);
            double feetY = players.y(i);
            double feetZ = players.z(i);
            double centreY = feetY + HEIGHT * 0.5D;

            double t = ((feetX - shot.originX()) * dx + (centreY - shot.originY()) * dy + (feetZ - shot.originZ()) * dz) / lengthSquared;
            // Past the end, or before the start: a stretch of flight is judged for what it covers,
            // and the stretch before it has what came before.
            if (t > 1.0D || t < 0.0D) continue;
            double along = shot.flownBefore() + t * length;
            if (along < rule.muzzleExclusion()) continue;

            double closestX = shot.originX() + t * dx;
            double closestY = shot.originY() + t * dy;
            double closestZ = shot.originZ() + t * dz;

            double toCentreX = feetX - closestX;
            double toCentreY = centreY - closestY;
            double toCentreZ = feetZ - closestZ;
            if (toCentreX * toCentreX + toCentreY * toCentreY + toCentreZ * toCentreZ > coarseRadiusSquared) continue;

            double gap = distanceToHitbox(closestX, closestY, closestZ, feetX, feetY, feetZ);
            if (gap > radius) continue;

            if (found.isEmpty()) {
                found = new ArrayList<>(2);
            }
            found.add(new NearMiss(id, along, gap, closestX, closestY, closestZ));
        }
        if (found.isEmpty()) return found;
        found.sort(Comparator.comparingDouble(NearMiss::missBlocks).thenComparingDouble(NearMiss::alongBlocks));
        return found;
    }

    /**
     * The one candidate the miss is credited to: whoever the shooter is already fighting if the
     * shot passed any of them, else whoever it passed closest to.
     */
    public static @NotNull Optional<NearMiss> choose(@NotNull List<NearMiss> candidates, @NotNull Predicate<UUID> alreadyFighting) {
        return candidates.stream()
                .filter(candidate -> alreadyFighting.test(candidate.victim()))
                .findFirst()
                .or(() -> candidates.stream().findFirst());
    }

    /** Distance from a point to a standing player's hitbox; zero when the point is inside it. */
    static double distanceToHitbox(double px, double py, double pz, double feetX, double feetY, double feetZ) {
        double gx = axisGap(px, feetX - HALF_WIDTH, feetX + HALF_WIDTH);
        double gy = axisGap(py, feetY, feetY + HEIGHT);
        double gz = axisGap(pz, feetZ - HALF_WIDTH, feetZ + HALF_WIDTH);
        return Math.sqrt(gx * gx + gy * gy + gz * gz);
    }

    private static double axisGap(double value, double min, double max) {
        if (value < min) return min - value;
        if (value > max) return value - max;
        return 0.0D;
    }
}
