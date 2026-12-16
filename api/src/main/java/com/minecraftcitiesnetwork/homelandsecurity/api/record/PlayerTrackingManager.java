package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The wanted-player tracking compass: an officer follows an action bar pointing at the last known
 * position of a tracked player.
 * <p>
 * Deliberately not live: the target's position is snapshotted every configured number of ticks,
 * and the compass points at the snapshot between refreshes. While the target sneaks or is under
 * potion invisibility the bar renders in its broken form, in which the heading, distance and height are replaced by a fixed text.
 * One session per officer; starting a new track replaces the previous one.
 * <p>
 * A target who logs out does not end the track. It is held, drawing nothing, until they are back
 * or the officer stops it: see {@link #isDrawing}.
 */
public interface PlayerTrackingManager {

    /**
     * Starts (or replaces) the officer's tracking session towards the given player.
     * <p>
     * An officer cannot track themselves: the needle would point at the person holding it, and a
     * bar that says a player is where they are standing is not a hunt. Refused here rather than
     * only on the screens that start one, so no caller can hand out a compass that means nothing.
     * <p>
     * Does nothing when tracking is switched off in the plugin's configuration, or when the target
     * is not online.
     *
     * @return {@link StartResult#STARTED} when the session began; otherwise why nothing changed, and
     *         any session the officer had goes on
     */
    @NotNull StartResult startTracking(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier, @NotNull String targetName);

    /**
     * What {@link #startTracking} would do now, without starting anything. Screens ask it to offer
     * a track only where one could start, and to say why one could not.
     *
     * @return {@link StartResult#STARTED} when a track could begin, otherwise why it could not
     */
    @NotNull StartResult canStart(@NotNull Player officer, @NotNull UUID targetUniqueIdentifier);

    /** What {@link #startTracking} did. */
    enum StartResult {
        /** The session began, replacing any the officer had. */
        STARTED,
        /** The officer is the target. */
        SELF,
        /** Tracking is switched off in the plugin's configuration. */
        SWITCHED_OFF,
        /** The target is not online. */
        OFFLINE
    }

    /**
     * Ends the officer's tracking session, clearing their bar.
     *
     * @return true when there was a session to end
     */
    boolean stopTracking(@NotNull UUID officerUniqueIdentifier);

    /** Whether the officer currently has a tracking session, held or drawing. */
    boolean isTracking(@NotNull UUID officerUniqueIdentifier);

    /**
     * Whether the officer's track is drawing on their action bar. A track held because its target
     * is offline draws nothing until the target is back, so whatever else would show there may.
     *
     * @return true while the officer has a track and its target is online; false when they have
     *         none or it is held
     */
    boolean isDrawing(@NotNull UUID officerUniqueIdentifier);

    /** The player the officer is tracking, empty when they are not tracking anyone. */
    @NotNull Optional<UUID> getTrackedTarget(@NotNull UUID officerUniqueIdentifier);
}
