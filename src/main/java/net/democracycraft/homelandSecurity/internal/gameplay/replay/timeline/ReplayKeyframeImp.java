package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframe;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayKeyframeEffect;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayProjectileShot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable implementation of {@link ReplayKeyframe}. Item bytes are cloned in and out, the effect
 * set is copied to an unmodifiable one, and the projectile invariant the interface documents is
 * enforced here so a keyframe that lies about its shot cannot be built at all.
 */
public final class ReplayKeyframeImp implements ReplayKeyframe {

    private final long timeMs;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;
    private final byte[] heldItemBytes;
    private final boolean teleportArrival;
    private final Set<ReplayKeyframeEffect> effects;
    private final @Nullable ReplayProjectileShot projectileShot;

    public ReplayKeyframeImp(
            long timeMs,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            byte @NotNull [] heldItemBytes,
            boolean teleportArrival,
            @NotNull Set<ReplayKeyframeEffect> effects,
            @Nullable ReplayProjectileShot projectileShot
    ) {
        Objects.requireNonNull(heldItemBytes, "heldItemBytes");
        Objects.requireNonNull(effects, "effects");
        if ((projectileShot == null) == effects.contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH)) {
            // The interface promises "present exactly when PROJECTILE_LAUNCH is among the effects".
            // Playback trusts that promise instead of null-checking, so break it loudly at build
            // time rather than quietly at render time.
            throw new IllegalArgumentException(
                    "a projectile shot must be present exactly when PROJECTILE_LAUNCH is among the effects");
        }
        this.timeMs = timeMs;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.heldItemBytes = heldItemBytes.clone();
        this.teleportArrival = teleportArrival;
        this.effects = Set.copyOf(effects);
        this.projectileShot = projectileShot;
    }

    /** This keyframe flagged as a snap, for the movement pass that finds a gap too fast even to run. */
    @NotNull ReplayKeyframeImp asTeleportArrival() {
        return new ReplayKeyframeImp(timeMs, x, y, z, yaw, pitch, heldItemBytes, true, effects, projectileShot);
    }

    /** This keyframe at another instant, for the nudge that keeps one track strictly ascending. */
    @NotNull ReplayKeyframeImp atTimeMs(long newTimeMs) {
        return new ReplayKeyframeImp(newTimeMs, x, y, z, yaw, pitch, heldItemBytes, teleportArrival, effects, projectileShot);
    }

    @Override
    public long getTimeMs() {
        return timeMs;
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    public double getZ() {
        return z;
    }

    @Override
    public float getYaw() {
        return yaw;
    }

    @Override
    public float getPitch() {
        return pitch;
    }

    @Override
    public byte @NotNull [] getHeldItemBytes() {
        return heldItemBytes.clone();
    }

    @Override
    public boolean isTeleportArrival() {
        return teleportArrival;
    }

    @Override
    public @NotNull Set<ReplayKeyframeEffect> getEffects() {
        return effects;
    }

    @Override
    public @Nullable ReplayProjectileShot getProjectileShot() {
        return projectileShot;
    }
}
