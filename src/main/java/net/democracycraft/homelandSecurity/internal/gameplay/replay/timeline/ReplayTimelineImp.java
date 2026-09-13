package net.democracycraft.homelandSecurity.internal.gameplay.replay.timeline;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable implementation of {@link ReplayTimeline}: the track list in the order the actors first
 * appeared in the fight, plus a by-actor index so playback does not scan the list every tick.
 */
public final class ReplayTimelineImp implements ReplayTimeline {

    private final long durationMs;
    private final UUID worldUniqueIdentifier;
    private final List<ReplayActorTrack> tracks;
    private final Map<UUID, ReplayActorTrack> tracksByActor;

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
            byActor.put(track.getActorUniqueIdentifier(), track);
        }
        this.tracksByActor = byActor;
    }

    @Override
    public long getDurationMs() {
        return durationMs;
    }

    @Override
    public @NotNull UUID getWorldUniqueIdentifier() {
        return worldUniqueIdentifier;
    }

    @Override
    public @NotNull List<ReplayActorTrack> getTracks() {
        return tracks;
    }

    @Override
    public @Nullable ReplayActorTrack getTrack(@NotNull UUID actorUniqueIdentifier) {
        return tracksByActor.get(actorUniqueIdentifier);
    }
}
