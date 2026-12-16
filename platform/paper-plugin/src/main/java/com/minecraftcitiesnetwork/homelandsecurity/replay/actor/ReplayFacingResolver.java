package com.minecraftcitiesnetwork.homelandsecurity.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import org.jetbrains.annotations.NotNull;

/**
 * Decides where an actor looks, in strict priority order:
 * <ol>
 *     <li><b>An authored facing wins outright.</b> Near an effect keyframe the recorded yaw and
 *     pitch face the victim or attacker by construction, and a swing must visibly aim at its
 *     target - travel direction would point it wherever the actor happened to be walking.</li>
 *     <li><b>Moving actors face their travel.</b> The lerp between distant keyframes barely
 *     changes the recorded look, so without this an actor walks long stretches sideways or
 *     backwards. Pitch is level, or tilted down while falling.</li>
 *     <li><b>Idle actors keep the recorded look.</b> A standing player was genuinely looking
 *     where the recording says.</li>
 * </ol>
 * In reverse playback the travel look flips: the actors retrace their steps, and facing the
 * instantaneous velocity would show a scene that walks the other way. They keep facing where
 * they were originally going and back out of it instead.
 * <p>
 * Pure math over primitives - no Bukkit, so tests drive it directly.
 */
public final class ReplayFacingResolver {

    /**
     * Level is not a tunable: it is what "looking straight ahead" means, and a server that wanted
     * walking actors tilted would be describing a different feature, not a different number.
     */
    public static final float LEVEL_PITCH_DEGREES = 0.0F;

    private ReplayFacingResolver() {
    }

    /**
     * The look while the playhead is near an effect keyframe: the keyframe-authored one, whatever
     * the actor is doing. Takes the rest of the arguments so the two forms read the same at the
     * call.
     *
     * @param physics         unused here; the same dials the other form reads
     * @param authoredFacing  the keyframe-authored look that overrides everything
     * @param deltaXBlocks    horizontal travel this render tick
     * @param deltaZBlocks    horizontal travel this render tick
     * @param falling         whether a fall is playing out
     * @param playbackDirection which way the playhead moves
     * @param idleYawDegrees  the recorded look
     * @param idlePitchDegrees the recorded look
     */
    public static @NotNull ReplayFacing resolve(
            @NotNull ReplayActorPhysicsSettings physics,
            @NotNull ReplayFacing authoredFacing,
            double deltaXBlocks,
            double deltaZBlocks,
            boolean falling,
            @NotNull PlaybackDirection playbackDirection,
            float idleYawDegrees,
            float idlePitchDegrees
    ) {
        return authoredFacing;
    }

    /**
     * @param physics         the tuned numbers this decision reads: the speed below which travel is
     *                        jitter, and how far down a falling actor looks. Passed in per call
     *                        rather than captured, because {@code /hs reload} swaps the instance
     * @param deltaXBlocks    horizontal travel this render tick
     * @param deltaZBlocks    horizontal travel this render tick
     * @param falling         whether a fall is playing out (tilts the travel look down)
     * @param playbackDirection which way the playhead moves: in reverse the travel look is
     *                        negated, so a retreating actor faces where it was originally going
     * @param idleYawDegrees  the recorded look, used when the actor is not meaningfully moving
     * @param idlePitchDegrees the recorded look, used when the actor is not meaningfully moving
     */
    public static @NotNull ReplayFacing resolve(
            @NotNull ReplayActorPhysicsSettings physics,
            double deltaXBlocks,
            double deltaZBlocks,
            boolean falling,
            @NotNull PlaybackDirection playbackDirection,
            float idleYawDegrees,
            float idlePitchDegrees
    ) {
        if (Math.hypot(deltaXBlocks, deltaZBlocks) <= physics.movingEpsilonBlocksPerTick()) {
            return new ReplayFacing(idleYawDegrees, idlePitchDegrees);
        }
        // signum() flips the deltas in reverse: the magnitude - and so the moving check above -
        // is untouched, only the direction of the look.
        return new ReplayFacing(
                travelYawDegrees(
                        deltaXBlocks * playbackDirection.signum(),
                        deltaZBlocks * playbackDirection.signum()),
                falling ? physics.fallingPitchDegrees() : LEVEL_PITCH_DEGREES
        );
    }

    /**
     * Minecraft yaw of a horizontal velocity: 0 facing south (+Z), 90 facing west (-X) - the same
     * convention the projectile launch already uses.
     */
    public static float travelYawDegrees(double deltaXBlocks, double deltaZBlocks) {
        return (float) Math.toDegrees(Math.atan2(-deltaXBlocks, deltaZBlocks));
    }
}
