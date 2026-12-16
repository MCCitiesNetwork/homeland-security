package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframe;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayKeyframeEffect;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/** Where a timeline's death is: the victim's track and the moment of its {@link ReplayKeyframeEffect#DEATH} keyframe. */
public final class ReplayDeaths {

    private ReplayDeaths() {
    }

    /** The track carrying the {@link ReplayKeyframeEffect#DEATH} keyframe - the victim's. */
    public static @NotNull Optional<ReplayActorTrack> findDeathTrack(@NotNull ReplayTimeline timeline) {
        return timeline.tracks().stream().filter(ReplayDeaths::carriesDeath).findFirst();
    }

    /** The moment of the track's death keyframe, in milliseconds. */
    public static long findDeathMomentMs(@NotNull ReplayActorTrack deathTrack) {
        return deathTrack.keyframes().stream()
                .filter(ReplayDeaths::isDeath)
                .mapToLong(ReplayKeyframe::timeMs)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The given track carries no DEATH keyframe."));
    }

    private static boolean carriesDeath(@NotNull ReplayActorTrack track) {
        return track.keyframes().stream().anyMatch(ReplayDeaths::isDeath);
    }

    private static boolean isDeath(@NotNull ReplayKeyframe keyframe) {
        return keyframe.effects().contains(ReplayKeyframeEffect.DEATH);
    }
}
