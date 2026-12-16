package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

/**
 * How a shot that hit nobody is judged to have been aimed at somebody, and how much of that judging
 * the server is willing to do.
 * <p>
 * The geometry half decides who a miss is credited to. The budget half is what keeps a shootout
 * from costing anything: a shooter is evaluated at most once per cooldown however many rounds they
 * fire, and a tick that would evaluate more shots than the cap drops the rest rather than fall
 * behind. Dropped shots record nothing, which is the cheap failure - the first landed hit opens the
 * fight a moment later anyway.
 *
 * @param nearMissRadius         how close, in blocks, the bullet's path has to pass to a player's
 *                               hitbox to count as having been aimed at them
 * @param muzzleExclusion        how far along the path, in blocks, a player must stand before they
 *                               can be a candidate; anyone closer is beside the shooter, not in
 *                               front of them
 * @param shooterCooldownTicks   how many ticks after one evaluation a shooter's further shots are
 *                               ignored
 * @param maxEvaluationsPerTick  how many shots may be evaluated against one tick's snapshot before
 *                               the rest are dropped
 * @param maxQueuedShots         how many shots may wait for the worker before new ones are dropped
 */
public record ShotIntentRule(
        double nearMissRadius,
        double muzzleExclusion,
        int shooterCooldownTicks,
        int maxEvaluationsPerTick,
        int maxQueuedShots
) {

    /**
     * What the shipped config says. One place so the built-in fallback and the tests cannot drift
     * from each other.
     */
    public static final @NotNull ShotIntentRule DEFAULT = new ShotIntentRule(1.5D, 1.0D, 10, 64, 1024);

    public ShotIntentRule {
        if (nearMissRadius < 0.0D) throw new IllegalArgumentException("nearMissRadius must not be negative");
        if (muzzleExclusion < 0.0D) throw new IllegalArgumentException("muzzleExclusion must not be negative");
        if (shooterCooldownTicks < 0) throw new IllegalArgumentException("shooterCooldownTicks must not be negative");
        if (maxEvaluationsPerTick <= 0) throw new IllegalArgumentException("maxEvaluationsPerTick must be positive");
        if (maxQueuedShots <= 0 || maxQueuedShots > MAX_QUEUE) {
            throw new IllegalArgumentException("maxQueuedShots must be between 1 and " + MAX_QUEUE);
        }
    }

    /** The widest queue the pipeline will allocate; it is backed by an array of this length. */
    public static final int MAX_QUEUE = 1 << 16;

    /**
     * The same geometry with the cooldown and the per-tick cap switched off, for measuring the
     * geometry alone. The queue keeps a bound because it is an array.
     */
    public @NotNull ShotIntentRule unbudgeted() {
        return new ShotIntentRule(nearMissRadius, muzzleExclusion, 0, Integer.MAX_VALUE, MAX_QUEUE);
    }
}
