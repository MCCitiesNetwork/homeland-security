package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Immutable implementation of {@link ReplayProjectileShot}. The projectile bytes are cloned in and
 * out, same defensive idiom as the attack DTOs.
 */
public final class ReplayProjectileShotImp implements ReplayProjectileShot {

    private final byte[] projectileBytes;
    private final double targetX;
    private final double targetY;
    private final double targetZ;
    private final int flightTicks;
    private final boolean firearm;

    public ReplayProjectileShotImp(
            byte @NotNull [] projectileBytes,
            double targetX,
            double targetY,
            double targetZ,
            int flightTicks
    ) {
        this(projectileBytes, targetX, targetY, targetZ, flightTicks, false);
    }

    public ReplayProjectileShotImp(
            byte @NotNull [] projectileBytes,
            double targetX,
            double targetY,
            double targetZ,
            int flightTicks,
            boolean firearm
    ) {
        Objects.requireNonNull(projectileBytes, "projectileBytes");
        this.projectileBytes = projectileBytes.clone();
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;
        this.flightTicks = flightTicks;
        this.firearm = firearm;
    }

    @Override
    public boolean isFirearm() {
        return firearm;
    }

    @Override
    public byte @NotNull [] getProjectileBytes() {
        return projectileBytes.clone();
    }

    @Override
    public double getTargetX() {
        return targetX;
    }

    @Override
    public double getTargetY() {
        return targetY;
    }

    @Override
    public double getTargetZ() {
        return targetZ;
    }

    @Override
    public int getFlightTicks() {
        return flightTicks;
    }
}
