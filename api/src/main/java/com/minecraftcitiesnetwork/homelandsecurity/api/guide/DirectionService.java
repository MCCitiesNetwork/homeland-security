package com.minecraftcitiesnetwork.homelandsecurity.api.guide;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Guides a player to an arbitrary location through the Directions plugin: its floating arrow, its
 * boss bar, its arrival handling and its cleanup.
 * <p>
 * One guidance per player is the dependency's own invariant - starting a new one replaces the
 * active one. Directions also cleans up by itself on arrival, on disconnect and on its shutdown;
 * this service adds the one escape it does not cover, stopping the guidance when the player
 * changes world, and feature-gates everything on the plugin being installed.
 */
public interface DirectionService {

    /**
     * Starts guiding a player toward a destination, replacing any guidance already active for
     * them. Arrival is horizontal, against the radius the Directions plugin configures, so a
     * destination above or below the player still completes.
     * <p>
     * A no-op when the Directions plugin is not installed, reported once in console.
     *
     * @param player      who to guide
     * @param destination where to
     */
    void startGuidance(@NotNull Player player, @NotNull Location destination);

    /**
     * Stops the player's active guidance, removing the arrow and the boss bar.
     *
     * @param player whose guidance to stop
     * @return true when there was one to stop
     */
    boolean stopGuidance(@NotNull Player player);

    /**
     * Whether this plugin has a guidance running for the player, best effort: Directions ends
     * sessions on arrival without telling us, so the flag can outlive the visuals until the next
     * start or stop. Treat it as may be guiding, never as proof.
     *
     * @param player the player to check
     * @return true while a guidance this plugin started is believed active
     */
    boolean isGuiding(@NotNull Player player);

    /**
     * Where the player's believed-active guidance points, letting arrival detectors stop only the
     * guidance that was theirs: a feature seeing its own location here may stop it, and must leave
     * anybody else's guidance alone.
     *
     * @param player the player to check
     * @return the destination of the guidance this plugin started, or empty when none is believed
     * active
     */
    @NotNull Optional<Location> getGuidanceDestination(@NotNull Player player);

    /**
     * Stops the player's guidance only when it points at the given destination (same world, same
     * block). This is the stop for feature cleanup paths: the guidance slot is one per player, so
     * a feature tearing down must not kill a guidance another feature started after it.
     *
     * @param player      whose guidance to maybe stop
     * @param destination the destination the caller's own guidance pointed at
     * @return true when a guidance to that destination was stopped
     */
    boolean stopGuidanceTo(@NotNull Player player, @NotNull Location destination);

    /**
     * Stops every guidance this plugin started. Shutdown path: Directions cleans its own sessions
     * when it disables, but this plugin disabling first must not leave its guidances running.
     */
    void stopAll();
}
