package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import com.sk89q.worldedit.math.BlockVector3;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.service.DirectionService;
import net.democracycraft.homelandSecurity.api.service.ProcessingGuideManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.ProcessingGuideConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.guide.AbstractCompassGuideManager;
import net.democracycraft.homelandSecurity.internal.gameplay.guide.CompassDisplayConfig;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

/**
 * Default {@link ProcessingGuideManager}: the shared compass machinery pointed at a fixed room.
 * <p>
 * The reference point is the <em>center</em> of the room's region; arrival is standing inside the
 * region, which stops the guide on its own. The Directions boss bar is paired with each session:
 * started with it, stopped with it - by destination, so a guidance another feature started later
 * stays alive.
 */
public class ProcessingGuideManagerImp extends AbstractCompassGuideManager<Region> implements ProcessingGuideManager {

    public ProcessingGuideManagerImp(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public void startGuide(@NotNull Player player, @NotNull Region room) {
        putSession(player.getUniqueId(), room);

        // The Directions boss bar points at the same region center the compass steers by; it runs
        // alongside the action bar and replaces whatever guidance the player had before.
        DirectionService directions = directionService();
        Location center = regionCenter(room, player.getWorld());
        if (directions != null && center != null) {
            directions.startGuidance(player, center);
        }
    }

    @Override
    public boolean stopGuide(@NotNull UUID playerUniqueIdentifier) {
        return endSession(playerUniqueIdentifier);
    }

    @Override
    public boolean isGuiding(@NotNull UUID playerUniqueIdentifier) {
        return hasSession(playerUniqueIdentifier);
    }

    @Override
    protected @Nullable CompassDisplayConfig displayConfig() {
        return guideConfig();
    }

    @Override
    protected @Nullable Location currentTarget(@NotNull Player player, @NotNull Region room) {
        return regionCenter(room, player.getWorld());
    }

    @Override
    protected boolean shouldStop(@NotNull Player player, @NotNull Region room, @NotNull Location center) {
        // Arrived: standing inside the region ends the guide; the arrival listener takes over.
        Location position = player.getLocation();
        return room.getWorldGuardRegion().contains(position.getBlockX(), position.getBlockY(), position.getBlockZ());
    }

    @Override
    protected void render(
            @NotNull Player player,
            @NotNull Region room,
            @NotNull Location center,
            @NotNull Map<String, String> basePlaceholders
    ) {
        ProcessingGuideConfig config = guideConfig();
        if (config == null) {
            return;
        }

        basePlaceholders.put("%processing_room%", room.getIdentifier());
        Component bar = config.getActionBar(basePlaceholders);
        if (bar != null) {
            player.sendActionBar(bar);
        }
    }

    @Override
    protected void onSessionEnded(@NotNull UUID playerUniqueIdentifier, @NotNull Region room, boolean playerOnline) {
        if (!playerOnline) {
            // Directions cleans up its own sessions on disconnect.
            return;
        }

        Player player = plugin.getServer().getPlayer(playerUniqueIdentifier);
        if (player == null) {
            return;
        }

        // Only the guidance this guide started: the targeted stop compares destinations, so a
        // guidance another feature started after this one stays alive.
        DirectionService directions = directionService();
        Location center = regionCenter(room, player.getWorld());
        if (directions != null && center != null) {
            directions.stopGuidanceTo(player, center);
        }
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

    private @Nullable DirectionService directionService() {
        try {
            return plugin.getDirectionService();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
