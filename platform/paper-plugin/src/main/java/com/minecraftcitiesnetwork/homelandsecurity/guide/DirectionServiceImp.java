package com.minecraftcitiesnetwork.homelandsecurity.guide;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.directions.DirectionsPlugin;
import com.minecraftcitiesnetwork.directions.navigation.NavigationService;
import com.minecraftcitiesnetwork.directions.navigation.Waypoint;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
 * <p>
 * This class is built on every server. Directions' types are named only inside the nested
 * {@link DirectionsBridge}, touched behind the enabled-plugin gate, so it stays loadable without them.
 */
public final class DirectionServiceImp implements DirectionService {

    private static final @NotNull String DIRECTIONS_PLUGIN_NAME = "Directions";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;

    /**
     * The destination of each guidance this plugin started, by player. Best effort by design:
     * Directions ends sessions on arrival without any callback, so entries can outlive the
     * visuals until the next start, stop, quit or world change. The destination is what lets a
     * feature's arrival detector stop its own guidance and leave any other feature's alone.
     */
    private final @NotNull Map<UUID, Location> guidedPlayers = new ConcurrentHashMap<>();

    /** Keeps the missing-plugin complaint to once per server session. */
    private final @NotNull AtomicBoolean warnedMissingDirections = new AtomicBoolean();

    public DirectionServiceImp(@NotNull Plugin plugin, @NotNull Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
    }

    @Override
    public void startGuidance(@NotNull Player player, @NotNull Location destination) {
        try {
            Optional<Plugin> directions = directions();
            if (directions.isPresent() && DirectionsBridge.start(directions.get(), player, destination)) {
                guidedPlayers.put(player.getUniqueId(), destination.clone());
            }
        } catch (RuntimeException | LinkageError directionsFailed) {
            StyledLog.warn(logger, "Directions", "Directions failed while starting a guidance for " + player.getName(), directionsFailed);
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
            Optional<Plugin> directions = directions();
            return (directions.isPresent() && DirectionsBridge.stop(directions.get(), player)) || believedGuiding;
        } catch (RuntimeException | LinkageError directionsFailed) {
            StyledLog.warn(logger, "Directions", "Directions failed while stopping the guidance of " + player.getName(), directionsFailed);
            return believedGuiding;
        }
    }

    @Override
    public boolean isGuiding(@NotNull Player player) {
        return guidedPlayers.containsKey(player.getUniqueId());
    }

    @Override
    public @NotNull Optional<Location> getGuidanceDestination(@NotNull Player player) {
        return Optional.ofNullable(guidedPlayers.get(player.getUniqueId())).map(Location::clone);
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
                Optional<Plugin> directions = directions();
                if (directions.isPresent()) {
                    DirectionsBridge.stop(directions.get(), online);
                }
            } catch (RuntimeException | LinkageError directionsAlreadyGone) {
                // Shutdown order is not ours to control; Directions cleans its own sessions when
                // it disables, so a failure here loses nothing.
            }
        }
        guidedPlayers.clear();
    }

    /**
     * Only the flag: Directions' own quit listener destroys the session, arrow and boss bar.
     */
    void playerQuit(@NotNull UUID player) {
        guidedPlayers.remove(player);
    }

    /**
     * The one escape Directions does not cover: its coordinate waypoints are world-less and
     * re-anchor wherever the player stands, so after a world change the arrow would point at the
     * same coordinates of the wrong world. A destination in another world is not walkable -
     * the guidance ends.
     */
    void playerChangedWorld(@NotNull Player player) {
        if (guidedPlayers.containsKey(player.getUniqueId())) {
            stopGuidance(player);
        }
    }

    /**
     * The running Directions plugin, or empty when it is not installed, not enabled, or not the
     * Directions this plugin was built against - warned the first time, so a missing dependency is a
     * visible configuration fact instead of a silently dead feature. Only once a plugin of that name is
     * enabled is {@link DirectionsBridge} touched, and with it any class of Directions'.
     */
    private @NotNull Optional<Plugin> directions() {
        Plugin directions = plugin.getServer().getPluginManager().getPlugin(DIRECTIONS_PLUGIN_NAME);
        if (directions != null && directions.isEnabled() && DirectionsBridge.isDirections(directions)) {
            return Optional.of(directions);
        }

        if (warnedMissingDirections.compareAndSet(false, true)) {
            StyledLog.warn(logger, "Directions",
                    "The Directions plugin is not installed or not enabled; guidance requests will be ignored until it is.");
        }
        return Optional.empty();
    }

    /**
     * The only place Directions' classes are named, lambdas included, so they resolve only once a
     * plugin called Directions is enabled. A lambda's types are resolved when it is made, before the
     * method it is handed to runs, so a lambda over a Directions type in the outer class would fail on
     * a server without Directions even behind an empty {@code Optional}.
     */
    private static final class DirectionsBridge {

        private DirectionsBridge() {
        }

        /** Whether {@code directions} is the Directions this plugin was built against. */
        static boolean isDirections(@NotNull Plugin directions) {
            return directions instanceof DirectionsPlugin;
        }

        /**
         * Starts a guidance to {@code destination}. startGpsNavigation stops the player's previous
         * session itself: one guidance per player is the dependency's invariant, not re-enforced here.
         * includeY false: arrival is horizontal, matching how the plugin's own guidance targets work (a
         * region center's height says nothing about where the player will stand).
         *
         * @return false when Directions has no navigation service to ask
         */
        static boolean start(@NotNull Plugin directions, @NotNull Player player, @NotNull Location destination) {
            NavigationService navigation = ((DirectionsPlugin) directions).getNavigationService();
            if (navigation == null) {
                return false;
            }
            navigation.startGpsNavigation(player, List.of(new Waypoint.Coordinates(
                    destination.getX(), destination.getY(), destination.getZ(), false)));
            return true;
        }

        /** Whether Directions stopped a guidance of {@code player}'s; false when it has no navigation service to ask. */
        static boolean stop(@NotNull Plugin directions, @NotNull Player player) {
            NavigationService navigation = ((DirectionsPlugin) directions).getNavigationService();
            return navigation != null && navigation.stopNavigation(player);
        }
    }
}
