package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import org.jetbrains.annotations.NotNull;

/**
 * What the miss recorder needs about a shot beyond its geometry, carried along with the segment
 * so it comes back with the result. Immutable, so one instance can ride every segment of an
 * arrow's flight.
 *
 * @param weaponBytes      the weapon as fired; empty when unknown
 * @param projectileBytes  the projectile item; empty for a bullet, which is not an item
 * @param yaw              the shooter's yaw when they fired
 * @param pitch            the shooter's pitch when they fired
 */
public record ShotDetails(
        byte @NotNull [] weaponBytes,
        byte @NotNull [] projectileBytes,
        float yaw,
        float pitch
) {

    public static final ShotDetails NONE = new ShotDetails(new byte[0], new byte[0], 0.0F, 0.0F);
}
