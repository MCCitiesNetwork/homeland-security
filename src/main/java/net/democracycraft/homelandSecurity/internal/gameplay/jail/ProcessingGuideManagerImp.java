package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import com.sk89q.worldedit.math.BlockVector3;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.service.ProcessingGuideManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.ProcessingGuideConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Default {@link ProcessingGuideManager}: one repeating task walks every guided officer and
 * re-renders their compass line.
 * <p>
 * The bearing is recomputed from scratch on every update - the guide is a compass, not a route, so
 * overshooting a room in any direction simply swings the needle around. The reference point is the
 * <em>center</em> of the room's region; arrival is standing inside the region, which stops the
 * guide on its own.
 */
public class ProcessingGuideManagerImp implements ProcessingGuideManager {

    /** Base task period; the configured update interval is applied by accumulation, hot. */
    private static final long BASE_PERIOD_TICKS = 2L;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Map<UUID, Region> guidedOfficers = new ConcurrentHashMap<>();

    private @Nullable BukkitTask baseTask;
    private long accumulatorTicks;
    private long frameCounter;

    public ProcessingGuideManagerImp(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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

    @Override
    public void startGuide(@NotNull Player player, @NotNull Region room) {
        guidedOfficers.put(player.getUniqueId(), room);
    }

    @Override
    public boolean stopGuide(@NotNull UUID playerUniqueIdentifier) {
        boolean wasGuiding = guidedOfficers.remove(playerUniqueIdentifier) != null;
        if (wasGuiding) {
            Player player = plugin.getServer().getPlayer(playerUniqueIdentifier);
            if (player != null) {
                player.sendActionBar(Component.empty());
            }
        }
        return wasGuiding;
    }

    @Override
    public boolean isGuiding(@NotNull UUID playerUniqueIdentifier) {
        return guidedOfficers.containsKey(playerUniqueIdentifier);
    }

    private void tick() {
        if (guidedOfficers.isEmpty()) {
            return;
        }

        ProcessingGuideConfig config = guideConfig();
        if (config == null) {
            return;
        }

        accumulatorTicks += BASE_PERIOD_TICKS;
        if (accumulatorTicks < config.getIntervalTicks()) {
            return;
        }
        accumulatorTicks = 0;
        frameCounter++;

        for (Map.Entry<UUID, Region> entry : new HashMap<>(guidedOfficers).entrySet()) {
            Player player = plugin.getServer().getPlayer(entry.getKey());
            if (player == null) {
                guidedOfficers.remove(entry.getKey());
                continue;
            }

            Region room = entry.getValue();
            Location center = regionCenter(room, player.getWorld());
            if (center == null || center.getWorld() == null) {
                stopGuide(entry.getKey());
                continue;
            }

            // Arrived: standing inside the region ends the guide; the arrival listener takes over.
            Location position = player.getLocation();
            if (position.getWorld().equals(center.getWorld())
                    && room.getWorldGuardRegion().contains(position.getBlockX(), position.getBlockY(), position.getBlockZ())) {
                stopGuide(entry.getKey());
                continue;
            }

            Component bar = config.getActionBar(buildPlaceholders(config, player, room, center));
            if (bar != null) {
                player.sendActionBar(bar);
            }
        }
    }

    private @NotNull Map<String, String> buildPlaceholders(
            @NotNull ProcessingGuideConfig config,
            @NotNull Player player,
            @NotNull Region room,
            @NotNull Location center
    ) {
        Location position = player.getLocation();
        double deltaX = center.getX() - position.getX();
        double deltaZ = center.getZ() - position.getZ();
        double deltaY = center.getY() - position.getY();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%processing_room%", room.getIdentifier());
        placeholders.put("%cardinal_direction%", config.getCompassName(compassIndexOfBearing(deltaX, deltaZ)));
        placeholders.put("%current_direction%", config.getCompassName(compassIndexOfYaw(position.getYaw())));
        placeholders.put("%distance%", Math.round(Math.hypot(deltaX, deltaZ)) + "m");

        String verticalIndicator = "";
        if (deltaY > config.getVerticalThreshold()) {
            verticalIndicator = config.getUpArrowFrame(frameCounter);
        } else if (deltaY < -config.getVerticalThreshold()) {
            verticalIndicator = config.getDownArrowFrame(frameCounter);
        }
        placeholders.put("%vertical_indicator%", verticalIndicator);

        return placeholders;
    }

    /**
     * The compass index (0=N clockwise to 7=NW) of the direction from the player to the target.
     * <p>
     * Minecraft yaw runs 0=south, 90=west; the bearing of a world-space delta expressed in that
     * convention is {@code atan2(-dx, dz)}, and each compass point owns a 45-degree slice centered
     * on it - which is what makes the needle sensitive to the intermediate directions too.
     */
    private static int compassIndexOfBearing(double deltaX, double deltaZ) {
        float bearingYaw = (float) Math.toDegrees(Math.atan2(-deltaX, deltaZ));
        return compassIndexOfYaw(bearingYaw);
    }

    private static int compassIndexOfYaw(float yaw) {
        // Yaw 0 = south = index 4 of the N-first compass; each 45 degrees advances one point.
        int southFirstIndex = (int) Math.floor((normalizeDegrees(yaw) + 22.5) / 45.0) % 8;
        return (southFirstIndex + 4) % 8;
    }

    private static double normalizeDegrees(float degrees) {
        double normalized = degrees % 360.0;
        return normalized < 0 ? normalized + 360.0 : normalized;
    }

    /**
     * The center of a region's box, the guide's reference point. The world comes from the region's
     * teleport flag when it has one, else from the guided player - regions do not carry a world of
     * their own.
     */
    public static @Nullable Location regionCenter(@NotNull Region region, @NotNull World fallbackWorld) {
        BlockVector3 minimum = region.getWorldGuardRegion().getMinimumPoint();
        BlockVector3 maximum = region.getWorldGuardRegion().getMaximumPoint();

        World world = region.getTeleportFlagLocation().map(Location::getWorld).orElse(fallbackWorld);
        if (world == null) {
            return null;
        }

        return new Location(world,
                (minimum.x() + maximum.x()) / 2.0 + 0.5,
                (minimum.y() + maximum.y()) / 2.0,
                (minimum.z() + maximum.z()) / 2.0 + 0.5);
    }

    private @Nullable ProcessingGuideConfig guideConfig() {
        try {
            return plugin.getProcessingGuideConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
