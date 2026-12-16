package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayProjectileShot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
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
    private final byte @NotNull [] heldItemBytes;
    private final boolean teleportArrival;
    private final @NotNull Set<ReplayKeyframeEffect> effects;
    private final @Nullable ReplayProjectileShot projectileShot;

    /** A keyframe with no projectile launch among its effects. */
    public ReplayKeyframeImp(
            long timeMs,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            byte @NotNull [] heldItemBytes,
            boolean teleportArrival,
            @NotNull Set<ReplayKeyframeEffect> effects
    ) {
        Objects.requireNonNull(heldItemBytes, "heldItemBytes");
        Objects.requireNonNull(effects, "effects");
        requireShotMatching(false, effects);
        this.timeMs = timeMs;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.heldItemBytes = heldItemBytes.clone();
        this.teleportArrival = teleportArrival;
        this.effects = Set.copyOf(effects);
        this.projectileShot = null;
    }

    /** A keyframe whose effects include the projectile launch that {@code projectileShot} describes. */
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
            @NotNull ReplayProjectileShot projectileShot
    ) {
        Objects.requireNonNull(heldItemBytes, "heldItemBytes");
        Objects.requireNonNull(effects, "effects");
        Objects.requireNonNull(projectileShot, "projectileShot");
        requireShotMatching(true, effects);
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

    private static void requireShotMatching(boolean hasShot, @NotNull Set<ReplayKeyframeEffect> effects) {
        if (hasShot != effects.contains(ReplayKeyframeEffect.PROJECTILE_LAUNCH)) {
            // The interface promises "present exactly when PROJECTILE_LAUNCH is among the effects".
            // Playback trusts that promise instead of null-checking, so break it loudly at build
            // time rather than quietly at render time.
            throw new IllegalArgumentException(
                    "a projectile shot must be present exactly when PROJECTILE_LAUNCH is among the effects");
        }
    }

    /** This keyframe flagged as a snap, for the movement pass that finds a gap too fast even to run. */
    @NotNull ReplayKeyframeImp asTeleportArrival() {
        return withShot(timeMs, true);
    }

    /** This keyframe at another instant, for the nudge that keeps one track strictly ascending. */
    @NotNull ReplayKeyframeImp atTimeMs(long newTimeMs) {
        return withShot(newTimeMs, teleportArrival);
    }

    private @NotNull ReplayKeyframeImp withShot(long atTimeMs, boolean arrival) {
        return projectileShot == null
                ? new ReplayKeyframeImp(atTimeMs, x, y, z, yaw, pitch, heldItemBytes, arrival, effects)
                : new ReplayKeyframeImp(atTimeMs, x, y, z, yaw, pitch, heldItemBytes, arrival, effects, projectileShot);
    }

    @Override
    public long timeMs() {
        return timeMs;
    }

    @Override
    public double x() {
        return x;
    }

    @Override
    public double y() {
        return y;
    }

    @Override
    public double z() {
        return z;
    }

    @Override
    public float yaw() {
        return yaw;
    }

    @Override
    public float pitch() {
        return pitch;
    }

    @Override
    public byte @NotNull [] heldItemBytes() {
        return heldItemBytes.clone();
    }

    @Override
    public boolean isTeleportArrival() {
        return teleportArrival;
    }

    @Override
    public @NotNull Set<ReplayKeyframeEffect> effects() {
        return effects;
    }

    @Override
    public @NotNull Optional<ReplayProjectileShot> projectileShot() {
        return Optional.ofNullable(projectileShot);
    }
}
