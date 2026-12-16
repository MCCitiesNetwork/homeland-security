package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayTimeline;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Immutable implementation of {@link ReplayTimeline}: the track list in the order the actors first
 * appeared in the fight, plus a by-actor index so playback does not scan the list every tick.
 */
public final class ReplayTimelineImp implements ReplayTimeline {

    private final long durationMs;
    private final @NotNull UUID worldUniqueIdentifier;
    private final @NotNull List<ReplayActorTrack> tracks;
    private final @NotNull Map<UUID, ReplayActorTrack> tracksByActor;

    public ReplayTimelineImp(
            long durationMs,
            @NotNull UUID worldUniqueIdentifier,
            @NotNull List<? extends ReplayActorTrack> tracks
    ) {
        Objects.requireNonNull(worldUniqueIdentifier, "worldUniqueIdentifier");
        Objects.requireNonNull(tracks, "tracks");
        this.durationMs = durationMs;
        this.worldUniqueIdentifier = worldUniqueIdentifier;
        this.tracks = List.copyOf(tracks);
        Map<UUID, ReplayActorTrack> byActor = new LinkedHashMap<>();
        for (ReplayActorTrack track : this.tracks) {
            byActor.put(track.actorUniqueIdentifier(), track);
        }
        this.tracksByActor = byActor;
    }

    @Override
    public long durationMs() {
        return durationMs;
    }

    @Override
    public @NotNull UUID worldUniqueIdentifier() {
        return worldUniqueIdentifier;
    }

    @Override
    public @NotNull List<ReplayActorTrack> tracks() {
        return tracks;
    }

    @Override
    public @NotNull Optional<ReplayActorTrack> getTrack(@NotNull UUID actorUniqueIdentifier) {
        return Optional.ofNullable(tracksByActor.get(actorUniqueIdentifier));
    }
}
