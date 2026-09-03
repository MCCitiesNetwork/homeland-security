package net.democracycraft.homelandSecurity.api.service;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The wanted-player tracking compass: an officer follows an action bar pointing at the last known
 * position of a tracked player.
 * <p>
 * Deliberately not live: the target's position is snapshotted every configured number of ticks,
 * and the compass points at the snapshot between refreshes. While the target sneaks or is under
 * potion invisibility the bar renders in its broken form, with the configured details obfuscated.
 * One session per officer; starting a new track replaces the previous one.
 */
public interface PlayerTrackingManager {

    /**
     * Starts (or replaces) the officer's tracking session towards the given player.
     * <p>
     * An officer cannot track themselves: the needle would point at the person holding it, and a
     * bar that says a player is where they are standing is not a hunt. Refused here rather than
     * only on the screens that start one, so no caller can hand out a compass that means nothing.
     */
    void startTracking(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier, @NotNull String targetName);

    /**
     * Ends the officer's tracking session, clearing their bar.
     *
     * @return true when there was a session to end
     */
    boolean stopTracking(@NotNull UUID officerUniqueIdentifier);

    /** Whether the officer currently has a tracking session. */
    boolean isTracking(@NotNull UUID officerUniqueIdentifier);

    /** The player the officer is tracking, or null when they are not tracking anyone. */
    @Nullable UUID getTrackedTarget(@NotNull UUID officerUniqueIdentifier);
}
