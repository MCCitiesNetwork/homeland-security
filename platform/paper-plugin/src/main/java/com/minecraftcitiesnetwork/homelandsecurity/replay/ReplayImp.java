package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.Replay;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponent;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The playhead mechanics every replay shares, and nothing else: state, direction, speed, and the
 * advance-and-clamp arithmetic of {@link #tick(long)}. What a tick <em>renders</em> is the
 * subclass's business, through {@link #renderTick(long, long)}.
 * <p>
 * The two boundary behaviours are asymmetric on purpose: reaching the end going forward freezes
 * the replay ({@link ReplayState#FINISHED} - the final tableau stays on stage until somebody
 * reverses or leaves), while reaching zero going backward merely pauses, because the start of a
 * fight is a beginning, not an ending.
 * <p>
 * The {@link ReplayComponent} identity -
 * the namespaced key naming the <em>kind</em> of replay, the name, the description - is left
 * unimplemented here on purpose: it can only be answered from what is being re-enacted, and a
 * playhead knows nothing about that.
 */
public abstract class ReplayImp implements Replay {

    private final @NotNull UUID uniqueIdentifier = UUID.randomUUID();

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplaySettings> replayConfig;

    // Concurrent set: join/leave run per-player while destroy() iterates
    protected final @NotNull Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    private volatile @NotNull ReplayState state = ReplayState.PREPARING;

    private volatile @NotNull PlaybackDirection direction = PlaybackDirection.FORWARD;

    private volatile double speedMultiplier;

    private volatile long playheadMs;

    /** When true, {@link #tick(long)} jumps the playhead over the timeline's dead stretches. */
    private volatile boolean skippingPauses;

    /**
     * Where the timeline's activity lies, or null when the subclass supplied none - and then
     * pause skipping quietly does nothing, because there is no cut list to skip by.
     */
    private final @Nullable ReplayActivityIntervals activityIntervals;

    protected ReplayImp(@NotNull Supplier<ReplaySettings> replayConfig) {
        this.replayConfig = Objects.requireNonNull(replayConfig, "replayConfig");
        this.speedMultiplier = replayConfig.get().defaultSpeedMultiplier();
        this.skippingPauses = !replayConfig.get().playFightPauses();
        this.activityIntervals = null;
    }

    /**
     * Constructor injection rather than a setter, deliberately: a setter called from the subclass
     * constructor is a this-escape before the subclass is initialized, and the cut list is as
     * immutable as the timeline it indexes anyway.
     */
    protected ReplayImp(
            @NotNull Supplier<ReplaySettings> replayConfig,
            @NotNull ReplayActivityIntervals activityIntervals
    ) {
        this.replayConfig = Objects.requireNonNull(replayConfig, "replayConfig");
        this.speedMultiplier = replayConfig.get().defaultSpeedMultiplier();
        // Skipping unless the config asks for real-time pauses: a fight can idle for minutes
        // between exchanges, and every viewer used to start their watch inside that dead air.
        this.skippingPauses = !replayConfig.get().playFightPauses();
        this.activityIntervals = Objects.requireNonNull(activityIntervals, "activityIntervals");
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull ReplayState state() {
        return state;
    }

    @Override
    public @NotNull PlaybackDirection direction() {
        return direction;
    }

    @Override
    public double speedMultiplier() {
        return speedMultiplier;
    }

    @Override
    public void setSpeedMultiplier(double speedMultiplier) {
        this.speedMultiplier = replayConfig.get().clampSpeed(speedMultiplier);
    }

    @Override
    public long playheadMs() {
        return playheadMs;
    }

    /** Moves a freshly built replay out of {@link ReplayState#PREPARING} and sets it playing. */
    public void start() {
        if (state == ReplayState.PREPARING) {
            state = ReplayState.PLAYING;
        }
    }

    @Override
    public void play() {
        if (state == ReplayState.PAUSED) {
            state = ReplayState.PLAYING;
        }
    }

    @Override
    public void pause() {
        if (state == ReplayState.PLAYING) {
            state = ReplayState.PAUSED;
        }
    }

    @Override
    public void reverse() {
        direction = direction.opposite();
        if (state == ReplayState.FINISHED || state == ReplayState.PAUSED) {
            state = ReplayState.PLAYING;
        }
    }

    @Override
    public void restart() {
        if (state == ReplayState.STOPPED) {
            return; // torn down is torn down; nothing left to rewind
        }
        long previousPlayheadMs = playheadMs;
        playheadMs = 0L;
        direction = PlaybackDirection.FORWARD;
        state = ReplayState.PLAYING;
        // Rendered like any scrub, so viewers see the scene rewind - and so threshold logic keyed
        // to renderTick crossings (the corpse swap in the murder replay) sees the playhead go back.
        renderTick(previousPlayheadMs, 0L);
    }

    @Override
    public boolean isSkippingPauses() {
        return skippingPauses;
    }

    @Override
    public void setSkippingPauses(boolean skippingPauses) {
        if (this.skippingPauses == skippingPauses) {
            return; // unchanged - and an unchanged mode must not rewind the replay
        }
        this.skippingPauses = skippingPauses;
        // Either way round, the story starts over: joining a skip mid-scene would jump-cut from
        // wherever the playhead happens to sit, and leaving one would resume inside dead time.
        restart();
    }

    /**
     * Advances the playhead by the elapsed real time, scaled by the speed magnitude and signed by
     * the direction, then renders the crossed interval. Does nothing unless the replay is
     * {@link ReplayState#PLAYING}: a finished replay is frozen, and further ticks must not move it.
     *
     * @param elapsedRealMs wall-clock milliseconds since the previous tick
     */
    public void tick(long elapsedRealMs) {
        if (state != ReplayState.PLAYING) {
            return;
        }

        long previousPlayheadMs = playheadMs;
        long durationMs = durationMs();
        long advanceMs = Math.round(elapsedRealMs * speedMultiplier) * direction.signum();
        long nextPlayheadMs = Math.clamp(previousPlayheadMs + advanceMs, 0L, durationMs);

        ReplayActivityIntervals intervals = activityIntervals;
        if (intervals != null && skippingPauses && !intervals.isInsideActivity(nextPlayheadMs)) {
            // Dead time: jump to the trimmed edge of the nearest action in the direction of
            // travel. The widened renderTick sweep below is safe - a dead stretch contains no
            // effect keyframes by construction (ReplayActivityIntervals pads every effect into an
            // active interval), so the jump can fire nothing the viewer should not see. With no
            // action left in this direction the jump lands on the boundary, and the normal end
            // handling freezes or pauses exactly as a real-time arrival would.
            nextPlayheadMs = direction == PlaybackDirection.FORWARD
                    ? Math.clamp(intervals.nextActiveTimeAfter(nextPlayheadMs), 0L, durationMs)
                    : Math.clamp(intervals.previousActiveTimeBefore(nextPlayheadMs), 0L, durationMs);
        }
        playheadMs = nextPlayheadMs;

        if (direction == PlaybackDirection.FORWARD && nextPlayheadMs >= durationMs) {
            state = ReplayState.FINISHED;
            onFrozenAtEnd();
        } else if (direction == PlaybackDirection.REVERSE && nextPlayheadMs <= 0) {
            state = ReplayState.PAUSED;
        }

        renderTick(previousPlayheadMs, nextPlayheadMs);
    }

    @Override
    public @NotNull Collection<UUID> viewers() {
        return Collections.unmodifiableSet(viewers);
    }

    @Override
    public boolean isViewer(@NotNull UUID playerUniqueIdentifier) {
        return viewers.contains(playerUniqueIdentifier);
    }

    /** Marks the replay {@link ReplayState#STOPPED}; only the destroy paths call this. */
    protected final void markStopped() {
        state = ReplayState.STOPPED;
    }

    /**
     * Renders everything between two playhead positions: poses at {@code playheadMs}, one-shot
     * effects of every keyframe the interval crossed. Called after the state handling of a tick,
     * so the final frame of a freeze is rendered too.
     */
    protected abstract void renderTick(long previousPlayheadMs, long playheadMs);

    /** The playhead just hit the end going forward and the replay froze there. */
    protected abstract void onFrozenAtEnd();

    /**
     * Destroys everything the replay put into the world. A stopped replay is never restarted.
     * <p>
     * The {@link ReplayComponent} name for it, and the only one: the actors and the markers a
     * replay owns are torn down through the same call, so nothing holding a component has to know
     * which kind it is holding.
     */
    @Override
    public abstract void destroy();
}
