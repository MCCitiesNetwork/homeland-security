package net.democracycraft.homelandSecurity.internal.service;

import com.minecraftcitiesnetwork.directions.DirectionsPlugin;
import com.minecraftcitiesnetwork.directions.navigation.NavigationService;
import com.minecraftcitiesnetwork.directions.navigation.Waypoint;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.DirectionService;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Delegates guidance to the running Directions plugin.
 * <p>
 * Integration, not reimplementation: the arrow, the boss bar, the arrival policy and the session
 * lifecycle are all the dependency's. What Directions already cleans by itself - arrival,
 * disconnect, its own shutdown, its non-persistent arrow stands surviving a crash - is left to
 * it. This class adds what it does not:
 * <ul>
 *   <li>a feature gate: without the plugin every call is a quiet no-op, warned once;</li>
 *   <li>the world-change escape: Directions re-anchors coordinate waypoints in whatever world the
 *       player stands in, so a world change would keep the arrow pointing at the same
 *       coordinates of the wrong world - the guidance is stopped instead;</li>
 *   <li>shutdown of this plugin's own guidances when it disables before Directions does.</li>
 * </ul>
 */
public class DirectionServiceImp implements DirectionService, Listener {

    private static final String DIRECTIONS_PLUGIN_NAME = "Directions";

    private final @NotNull HomelandSecurity plugin;

    /**
     * The destination of each guidance this plugin started, by player. Best effort by design:
     * Directions ends sessions on arrival without any callback, so entries can outlive the
     * visuals until the next start, stop, quit or world change. The destination is what lets a
     * feature's arrival detector stop its own guidance and leave any other feature's alone.
     */
    private final Map<UUID, Location> guidedPlayers = new ConcurrentHashMap<>();

    /** Keeps the missing-plugin complaint to once per server session. */
    private final AtomicBoolean warnedMissingDirections = new AtomicBoolean();

    public DirectionServiceImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void startGuidance(@NotNull Player player, @NotNull Location destination) {
        NavigationService navigation = navigationService();
        if (navigation == null) {
            return;
        }

        // startGpsNavigation stops the player's previous session itself: one guidance per player
        // is the dependency's invariant, not re-enforced here. includeY false: arrival is
        // horizontal, matching how the plugin's own guidance targets work (a region center's
        // height says nothing about where the player will stand).
        try {
            navigation.startGpsNavigation(player, List.of(new Waypoint.Coordinates(
                    destination.getX(), destination.getY(), destination.getZ(), false)));
            guidedPlayers.put(player.getUniqueId(), destination.clone());
        } catch (Exception directionsFailed) {
            StyledLog.warn(plugin.getComponentLogger(), "Directions",
                    "Directions failed while starting a guidance for " + player.getName() + ": " + directionsFailed.getMessage());
        }
    }

    @Override
    public boolean stopGuidance(@NotNull Player player) {
        // Our tracking clears first, whatever Directions says: a stop request means this plugin no
        // longer considers the player guided. Their stopNavigation on a session that already ended
        // (arrival, quit) just returns false - verified in their sources, it never throws - and
        // the catch keeps even an unexpected failure on their side from reaching our callers.
        boolean believedGuiding = guidedPlayers.remove(player.getUniqueId()) != null;

        try {
            NavigationService navigation = navigationService();
            if (navigation == null) {
                return believedGuiding;
            }
            return navigation.stopNavigation(player) || believedGuiding;
        } catch (Exception directionsFailed) {
            StyledLog.warn(plugin.getComponentLogger(), "Directions",
                    "Directions failed while stopping the guidance of " + player.getName() + ": " + directionsFailed.getMessage());
            return believedGuiding;
        }
    }

    @Override
    public boolean isGuiding(@NotNull Player player) {
        return guidedPlayers.containsKey(player.getUniqueId());
    }

    @Override
    public @Nullable Location getGuidanceDestination(@NotNull Player player) {
        Location destination = guidedPlayers.get(player.getUniqueId());
        return destination != null ? destination.clone() : null;
    }

    @Override
    public boolean stopGuidanceTo(@NotNull Player player, @NotNull Location destination) {
        Location believed = guidedPlayers.get(player.getUniqueId());
        if (believed == null || !sameBlock(believed, destination)) {
            return false;
        }
        return stopGuidance(player);
    }

    private static boolean sameBlock(@NotNull Location first, @NotNull Location second) {
        return Objects.equals(first.getWorld(), second.getWorld())
                && first.getBlockX() == second.getBlockX()
                && first.getBlockY() == second.getBlockY()
                && first.getBlockZ() == second.getBlockZ();
    }

    @Override
    public void stopAll() {
        for (UUID playerId : guidedPlayers.keySet()) {
            Player online = plugin.getServer().getPlayer(playerId);
            if (online == null) {
                continue;
            }
            try {
                NavigationService navigation = navigationService();
                if (navigation != null) {
                    navigation.stopNavigation(online);
                }
            } catch (Exception directionsAlreadyGone) {
                // Shutdown order is not ours to control; Directions cleans its own sessions when
                // it disables, so a failure here loses nothing.
            }
        }
        guidedPlayers.clear();
    }

    /**
     * Only the flag: Directions' own quit listener destroys the session, arrow and boss bar.
     */
    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        guidedPlayers.remove(event.getPlayer().getUniqueId());
    }

    /**
     * The one escape Directions does not cover: its coordinate waypoints are world-less and
     * re-anchor wherever the player stands, so after a world change the arrow would point at the
     * same coordinates of the wrong world. A destination in another world is not walkable -
     * the guidance ends.
     */
    @EventHandler
    public void onPlayerChangedWorld(@NotNull PlayerChangedWorldEvent event) {
        if (guidedPlayers.containsKey(event.getPlayer().getUniqueId())) {
            stopGuidance(event.getPlayer());
        }
    }

    /**
     * The live navigation service of the running Directions plugin, or null when it is not
     * installed or not enabled - warned the first time, so a missing dependency is a visible
     * configuration fact instead of a silently dead feature.
     */
    private @Nullable NavigationService navigationService() {
        Plugin directions = plugin.getServer().getPluginManager().getPlugin(DIRECTIONS_PLUGIN_NAME);
        if (directions instanceof DirectionsPlugin directionsPlugin && directions.isEnabled()) {
            return directionsPlugin.getNavigationService();
        }

        if (warnedMissingDirections.compareAndSet(false, true)) {
            StyledLog.warn(plugin.getComponentLogger(), "Directions",
                    "The Directions plugin is not installed or not enabled; guidance requests will be ignored until it is.");
        }
        return null;
    }
}
