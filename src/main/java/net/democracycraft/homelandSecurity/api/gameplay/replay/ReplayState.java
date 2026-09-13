package net.democracycraft.homelandSecurity.api.gameplay.replay;

/**
 * Lifecycle of a replay.
 * <p>
 * {@link #FINISHED} is the frozen end: the playhead sits on the last instant and every actor
 * holds its final pose until somebody reverses or the last viewer leaves. It is deliberately not
 * a terminal state - only {@link #STOPPED} is.
 */
public enum ReplayState {

    /** Building the timeline: resolving skins, reconstructing positions, finding paths. */
    PREPARING,

    /** The playhead is advancing, in either direction. */
    PLAYING,

    /** Halted mid-timeline; resumes where it stopped. */
    PAUSED,

    /** Frozen on the final instant. Leaves this state only through a reverse or a teardown. */
    FINISHED,

    /** Torn down. A stopped replay is never restarted; a new one is built instead. */
    STOPPED
}
