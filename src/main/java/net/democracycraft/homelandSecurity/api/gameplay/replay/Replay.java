package net.democracycraft.homelandSecurity.api.gameplay.replay;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * A packet-rendered re-enactment that a set of viewers - and nobody else - can watch.
 * <p>
 * A replay owns a playhead over a fixed-length timeline. The playhead advances in real time,
 * scaled by {@link #getSpeedMultiplier()} and signed by {@link #getDirection()}; reaching the end
 * going forward freezes the replay ({@link ReplayState#FINISHED}) rather than ending it, and
 * reaching zero going backward pauses it at the start. Nothing about a replay is persisted -
 * only the per-viewer session data needed to restore a player is, and that belongs to the
 * manager, not to the replay.
 */
public interface Replay extends ReplayComponent {

    /** This replay's own identity. */
    @NotNull UUID getUniqueIdentifier();

    /**
     * Everything on this replay's stage and in its script, indexed by kind. A replay is not itself
     * a stage component - it <em>is</em> the stage - so it holds its parts here rather than being
     * one of them.
     */
    @NotNull ReplayComponentManager getComponents();

    /** Releases every component and everything the replay put into the world. */
    void destroy();

    @NotNull ReplayState getState();

    @NotNull PlaybackDirection getDirection();

    /** The current speed magnitude. Always positive; direction carries the sign. */
    double getSpeedMultiplier();

    /** Sets the speed magnitude, clamped to the configured bounds. Applies in both directions. */
    void setSpeedMultiplier(double speedMultiplier);

    /** Milliseconds of timeline time the playhead sits on, in {@code [0, getDurationMs()]}. */
    long getPlayheadMs();

    /** Total timeline length in milliseconds. */
    long getDurationMs();

    /** Resumes a {@link ReplayState#PAUSED} replay. A frozen one resumes only through {@link #reverse()}. */
    void play();

    /** Halts the playhead where it is. */
    void pause();

    /** Flips the direction and, if the replay was frozen at the end or paused, sets it playing. */
    void reverse();

    /**
     * Sends the playhead back to zero and sets the replay playing forward - whatever state it was
     * in, except {@link ReplayState#STOPPED}, which is terminal and stays that way. The jump back
     * renders like any scrub, so viewers see the scene rewind.
     */
    void restart();

    /**
     * Whether the fight's idle stretches are being skipped. Off by default: dead time plays out
     * in real time, exactly as recorded.
     */
    boolean isSkippingPauses();

    /**
     * Turns skipping of the fight's idle stretches on or off. Walking and fighting always play out
     * visibly; only truly idle time is jumped over. Changing the value
     * {@link #restart() restarts} playback from the beginning, forward and playing; setting the
     * value it already has does nothing.
     */
    void setSkippingPauses(boolean skippingPauses);

    /** The players currently watching. Only they receive any packet of this replay. */
    @NotNull Collection<UUID> getViewers();

    boolean isViewer(@NotNull UUID playerUniqueIdentifier);
}
