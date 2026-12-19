package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.OptionalLong;

/**
 * What the miss recorder needs about a shot beyond its geometry, carried along with the segment
 * so it comes back with the result. One instance rides every segment of an arrow's flight.
 *
 * @param weaponBytes      the weapon as fired; empty when unknown
 * @param projectileBytes  the projectile item; empty for a bullet, which is not an item
 * @param yaw              the shooter's yaw when they fired
 * @param pitch            the shooter's pitch when they fired
 * @param firedTick        when it was fired, which says in which life of the shooter a miss was
 *                         begun; empty when not known
 * @param volley           what it was fired together with, which says whether it was a miss at all
 */
public record ShotDetails(
        byte @NotNull [] weaponBytes,
        byte @NotNull [] projectileBytes,
        float yaw,
        float pitch,
        @NotNull OptionalLong firedTick,
        @NotNull ShotVolley volley
) {

    public static final @NotNull ShotDetails NONE = new ShotDetails(new byte[0], new byte[0], 0.0F, 0.0F, OptionalLong.empty());

    /** A shot fired with nothing else, that has hit nobody and is no longer flying. */
    public ShotDetails(byte @NotNull [] weaponBytes, byte @NotNull [] projectileBytes, float yaw, float pitch,
                       @NotNull OptionalLong firedTick) {
        this(weaponBytes, projectileBytes, yaw, pitch, firedTick, new ShotVolley());
    }
}
