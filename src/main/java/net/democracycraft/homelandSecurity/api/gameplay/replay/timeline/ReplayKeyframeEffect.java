package net.democracycraft.homelandSecurity.api.gameplay.replay.timeline;

/**
 * A one-shot event attached to a keyframe, fired when the playhead crosses its instant.
 * <p>
 * {@link #SWING}, {@link #HURT} and {@link #PROJECTILE_LAUNCH} replay identically in both
 * directions - a swing looks like a swing backwards too. {@link #DEATH} is different: it is a
 * threshold, not a one-shot, so crossing it backwards undoes it (the corpse hides, the victim's
 * actor returns).
 */
public enum ReplayKeyframeEffect {

    /** The actor swings their main arm. */
    SWING,

    /** The actor flashes red - the hurt animation. */
    HURT,

    /** The victim dies here. Threshold-crossing: reversible, and it anchors the corpse swap. */
    DEATH,

    /** A projectile leaves the actor towards the keyframe's {@link ReplayKeyframe#getProjectileShot()}. */
    PROJECTILE_LAUNCH
}
