package com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What the replay knows about the playhead that steers one actor's move, apart from the pose.
 *
 * @param navigation     the keyframe segment the playhead sits in, empty when there is none (a
 *                       single-keyframe track, a scrub). With a segment the actor walks the routed
 *                       way between its keyframes - around walls, through doors, like a mob - and
 *                       only falls back to the pose's straight line while no route is known
 * @param authoredFacing the effect keyframe whose authored yaw and pitch override the actor's
 *                       travel-derived look - present while the playhead sits within the facing
 *                       window of one of this actor's effect keyframes, because that look faces the
 *                       victim or attacker by construction
 */
public record ReplayActorGuidance(
        @NotNull Optional<ReplayNavigationContext> navigation,
        @NotNull Optional<ReplayKeyframe> authoredFacing
) {

    private static final @NotNull ReplayActorGuidance NONE = new ReplayActorGuidance(Optional.empty(), Optional.empty());

    /** No segment and no authored look: the pose's straight line, faced the way it travels. */
    public static @NotNull ReplayActorGuidance none() {
        return NONE;
    }
}
