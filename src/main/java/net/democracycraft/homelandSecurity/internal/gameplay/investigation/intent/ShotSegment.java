package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The path one shot took, from the muzzle to wherever it stopped.
 * <p>
 * Plain numbers on purpose. This is what an event handler captures and hands to the worker, so it
 * must be buildable in a few hundred nanoseconds on whichever thread the shot event arrives on,
 * and readable on another thread afterwards. Nothing in it is a Bukkit object.
 * <p>
 * For a WeaponMechanics projectile the end is where {@code ProjectileEndEvent} says it stopped -
 * which is also the free line-of-sight check, because a player standing beyond the end had a wall
 * between them and the shooter. For an arrow it is one tick's stretch of its flight.
 *
 * @param shooter      the player who fired
 * @param world        the world the shot was fired in; a player in another world is never a candidate
 * @param tick         the server tick the shot was fired on, which the cooldown counts in
 * @param rateLimited  whether the shooter cooldown applies. A gun shot is; one tick's stretch of an
 *                     arrow's flight is not, because the corridor is only complete if every stretch
 *                     is judged, and a bow cannot be fired fast enough to need the limit
 * @param details      what the recorder needs beyond the geometry, or null when nothing will be
 *                     recorded from this segment
 */
public record ShotSegment(
        @NotNull UUID shooter,
        @NotNull UUID world,
        double originX,
        double originY,
        double originZ,
        double endX,
        double endY,
        double endZ,
        long tick,
        boolean rateLimited,
        @Nullable ShotDetails details
) {

    /** A rate-limited shot with nothing to record beyond its geometry. */
    public ShotSegment(@NotNull UUID shooter, @NotNull UUID world,
                       double originX, double originY, double originZ,
                       double endX, double endY, double endZ, long tick) {
        this(shooter, world, originX, originY, originZ, endX, endY, endZ, tick, true, null);
    }
}
