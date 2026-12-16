package com.minecraftcitiesnetwork.homelandsecurity.guide;

import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The machinery every compass action bar shares: one repeating task for all sessions of the
 * feature, the configured cadence applied by accumulation so a reload retunes it hot, the
 * eight-point compass math, and the placeholder set computed from the player and the target -
 * {@code %cardinal_direction%}, {@code %current_direction%}, {@code %distance%},
 * {@code %vertical_indicator%}.
 * <p>
 * The bearing is recomputed from scratch on every update - a compass, not a route: overshooting
 * the target in any direction simply swings the needle around. What varies per feature is only
 * what a session tracks ({@code S}), where its target currently is, when it ends, and how the
 * line is rendered - the four hooks.
 *
 * @param <S> the per-session state of the concrete guide
 */
public abstract class AbstractCompassGuideManager<S> {

    /** Base task period; the configured update interval is applied by accumulation, hot. */
    protected static final long BASE_PERIOD_TICKS = 2L;

    protected final @NotNull Plugin plugin;
    protected final @NotNull Supplier<PlayerTrackingSettings> playerTrackingConfig;
    protected final @NotNull Supplier<ProcessingGuideSettings> processingGuideConfig;
    protected final @NotNull Supplier<DirectionService> directionService;
    private final @NotNull Map<UUID, S> sessions = new ConcurrentHashMap<>();

    private @Nullable BukkitTask baseTask;
    private long accumulatorTicks;
    private long elapsedTicks;
    protected long frameCounter;

    protected AbstractCompassGuideManager(@NotNull Plugin plugin, @NotNull Supplier<PlayerTrackingSettings> playerTrackingConfig,
            @NotNull Supplier<ProcessingGuideSettings> processingGuideConfig, @NotNull Supplier<DirectionService> directionService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.playerTrackingConfig = playerTrackingConfig;
        this.processingGuideConfig = processingGuideConfig;
        this.directionService = directionService;
    }

    public void start() {
        if (baseTask != null) {
            return;
        }
        baseTask = new BukkitRunnable() {
            @Override
            public void run() {
                tick();
            }
        }.runTaskTimer(plugin, BASE_PERIOD_TICKS, BASE_PERIOD_TICKS);
    }

    protected void putSession(@NotNull UUID playerUniqueIdentifier, @NotNull S session) {
        sessions.put(playerUniqueIdentifier, session);
    }

    protected @NotNull Optional<S> getSession(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(sessions.get(playerUniqueIdentifier));
    }

    protected boolean hasSession(@NotNull UUID playerUniqueIdentifier) {
        return sessions.containsKey(playerUniqueIdentifier);
    }

    /**
     * The base ticks elapsed since the task started - the monotonic clock subclasses schedule
     * their own slower work by, such as the tracker's target snapshots.
     */
    protected long elapsedTicks() {
        return elapsedTicks;
    }

    /**
     * Ends a session: forgets it, clears the bar, and gives the subclass its
     * {@link #onSessionEnded} to release whatever the session held.
     *
     * @return true when there was a session to end
     */
    protected boolean endSession(@NotNull UUID playerUniqueIdentifier) {
        S session = sessions.remove(playerUniqueIdentifier);
        if (session == null) {
            return false;
        }

        Player player = plugin.getServer().getPlayer(playerUniqueIdentifier);
        if (player != null) {
            player.sendActionBar(Component.empty());
        }
        onSessionEnded(playerUniqueIdentifier, session, player != null);
        return true;
    }

    private void tick() {
        elapsedTicks += BASE_PERIOD_TICKS;

        if (sessions.isEmpty()) {
            return;
        }

        Optional<? extends CompassDisplaySettings> loaded = displayConfig();
        if (loaded.isEmpty()) {
            return;
        }
        CompassDisplaySettings config = loaded.orElseThrow();

        accumulatorTicks += BASE_PERIOD_TICKS;
        if (accumulatorTicks < config.intervalTicks()) {
            return;
        }
        accumulatorTicks = 0;
        frameCounter++;

        // Defensive copy: endSession mutates the map mid-loop.
        for (Map.Entry<UUID, S> entry : new HashMap<>(sessions).entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player == null) {
                // Gone players are evicted silently; their bar died with them.
                sessions.remove(entry.getKey());
                onSessionEnded(entry.getKey(), entry.getValue(), false);
                continue;
            }

            S session = entry.getValue();
            if (endedBeforeDrawing(player, session) || isWaiting(player, session)) {
                continue;
            }
            Optional<Location> located = currentTarget(player, session).filter(location -> location.getWorld() != null);
            if (located.isEmpty()) {
                endSession(entry.getKey());
                continue;
            }
            Location target = located.orElseThrow();

            if (!player.getWorld().equals(target.getWorld())) {
                // A compass cannot point across worlds; what that means is the feature's call.
                onTargetWorldMismatch(player, session);
                continue;
            }

            if (shouldStop(player, session, target)) {
                endSession(entry.getKey());
                continue;
            }

            render(player, session, target, buildCompassPlaceholders(config, Positions.of(player), target));
        }
    }

    /**
     * The shared placeholder set computed from where the player stands and where the target lies.
     */
    protected @NotNull Map<String, String> buildCompassPlaceholders(
            @NotNull CompassDisplaySettings config,
            @NotNull Location position,
            @NotNull Location target
    ) {
        double deltaX = target.getX() - position.getX();
        double deltaZ = target.getZ() - position.getZ();
        double deltaY = target.getY() - position.getY();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%cardinal_direction%", config.getCompassName(compassIndexOfBearing(deltaX, deltaZ)));
        placeholders.put("%current_direction%", config.getCompassName(CompassPoints.indexOfYaw(position.getYaw())));
        placeholders.put("%distance%", Math.round(Math.hypot(deltaX, deltaZ)) + "m");

        String verticalIndicator = "";
        if (deltaY > config.verticalThreshold()) {
            verticalIndicator = config.getUpArrowFrame(frameCounter);
        } else if (deltaY < -config.verticalThreshold()) {
            verticalIndicator = config.getDownArrowFrame(frameCounter);
        }
        placeholders.put("%vertical_indicator%", verticalIndicator);

        return placeholders;
    }

    /**
     * The feature's display config, re-read every pass so a reload retunes the cadence without
     * rescheduling. Empty while the plugin is still booting - the tick simply skips.
     */
    protected abstract @NotNull Optional<? extends CompassDisplaySettings> displayConfig();

    /**
     * Where the session's target currently lies. Empty ends the session (bar cleared,
     * {@link #onSessionEnded} called) - the place a feature notices its target is gone.
     */
    protected abstract @NotNull Optional<Location> currentTarget(@NotNull Player player, @NotNull S session);

    /**
     * Whether the session reached its natural end this pass - arrival, for guides that have one.
     */
    protected abstract boolean shouldStop(@NotNull Player player, @NotNull S session, @NotNull Location target);

    /**
     * Renders the line for one session. The base placeholders carry the four shared values; the
     * feature adds its own and picks its template.
     */
    protected abstract void render(
            @NotNull Player player,
            @NotNull S session,
            @NotNull Location target,
            @NotNull Map<String, String> basePlaceholders
    );

    /**
     * Called whenever a session leaves the map through the base - explicit end, dead target or
     * gone player - so the feature can release what the session held (a paired guidance, a
     * farewell message). {@code playerOnline} distinguishes a cleanup that can still touch the
     * player from one that cannot.
     */
    protected void onSessionEnded(@NotNull UUID playerUniqueIdentifier, @NotNull S session, boolean playerOnline) {
    }

    /**
     * Asked first of every session each pass: whether the feature ends it now, before anything is
     * drawn, as a track ends when tracking is switched off or the officer may no longer track. The
     * feature ends it itself, through {@link #endSession}, and answers true. The default ends nothing.
     */
    protected boolean endedBeforeDrawing(@NotNull Player player, @NotNull S session) {
        return false;
    }

    /**
     * Whether the session is held this pass, drawing nothing, as a track is while its target is
     * offline. The default never holds.
     */
    protected boolean isWaiting(@NotNull Player player, @NotNull S session) {
        return false;
    }

    /**
     * The player and the target are in different worlds. The default ends the session; a feature
     * that prefers to keep it alive (rendering a degraded line) overrides this.
     */
    protected void onTargetWorldMismatch(@NotNull Player player, @NotNull S session) {
        endSession(player.getUniqueId());
    }

    /**
     * The compass index (0=N clockwise to 7=NW) of the direction from the player to the target.
     * <p>
     * Minecraft yaw runs 0=south, 90=west; the bearing of a world-space delta expressed in that
     * convention is {@code atan2(-dx, dz)}, and each compass point owns a 45-degree slice centered
     * on it - which is what makes the needle sensitive to the intermediate directions too.
     */
    protected static int compassIndexOfBearing(double deltaX, double deltaZ) {
        float bearingYaw = (float) Math.toDegrees(Math.atan2(-deltaX, deltaZ));
        return CompassPoints.indexOfYaw(bearingYaw);
    }
}
