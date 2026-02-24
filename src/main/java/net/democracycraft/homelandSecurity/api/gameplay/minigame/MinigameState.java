package net.democracycraft.homelandSecurity.api.gameplay.minigame;

/**
 * Represents the current state of a minigame.
 */
public enum MinigameState {
    PENDING,
    RUNNING,
    PAUSED,
    COMPLETED,
    TIMED_OUT,
    CANCELLED,
    FORCED_WIN,
    FORCED_LOSS
}
