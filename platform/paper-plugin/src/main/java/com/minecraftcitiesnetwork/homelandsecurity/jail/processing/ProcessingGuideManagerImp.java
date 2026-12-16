package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingSettings;
import com.sk89q.worldedit.math.BlockVector3;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.DirectionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.ProcessingGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import com.minecraftcitiesnetwork.homelandsecurity.guide.AbstractCompassGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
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

    public ProcessingGuideManagerImp(@NotNull Plugin plugin, @NotNull Supplier<PlayerTrackingSettings> playerTrackingConfig,
            @NotNull Supplier<ProcessingGuideSettings> processingGuideConfig, @NotNull Supplier<DirectionService> directionService) {
        super(plugin, playerTrackingConfig, processingGuideConfig, directionService);
    }

    @Override
    public void startGuide(@NotNull Player player, @NotNull Region room) {
        putSession(player.getUniqueId(), room);

        // The Directions boss bar points at the same region center the compass steers by; it runs
        // alongside the action bar and replaces whatever guidance the player had before.
        directionService().ifPresent(directions ->
                regionCenter(room, player.getWorld()).ifPresent(center -> directions.startGuidance(player, center)));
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
    protected @NotNull Optional<ProcessingGuideSettings> displayConfig() {
        return guideConfig();
    }

    @Override
    protected @NotNull Optional<Location> currentTarget(@NotNull Player player, @NotNull Region room) {
        return regionCenter(room, player.getWorld());
    }

    @Override
    protected boolean shouldStop(@NotNull Player player, @NotNull Region room, @NotNull Location center) {
        // Arrived: standing inside the region ends the guide; the arrival listener takes over.
        Location position = Positions.of(player);
        return room.worldGuardRegion().contains(position.getBlockX(), position.getBlockY(), position.getBlockZ());
    }

    @Override
    protected void render(
            @NotNull Player player,
            @NotNull Region room,
            @NotNull Location center,
            @NotNull Map<String, String> basePlaceholders
    ) {
        Optional<ProcessingGuideSettings> loaded = guideConfig();
        if (loaded.isEmpty()) {
            return;
        }
        ProcessingGuideSettings config = loaded.orElseThrow();

        basePlaceholders.put("%processing_room%", room.identifier());
        config.getActionBar(basePlaceholders).ifPresent(player::sendActionBar);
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
        directionService().ifPresent(directions ->
                regionCenter(room, player.getWorld()).ifPresent(center -> directions.stopGuidanceTo(player, center)));
    }

    /**
     * The center of a region's box, the guide's reference point. The world comes from the region's
     * teleport flag when it has one, else from the guided player - regions do not carry a world of
     * their own.
     */
    public static @NotNull Optional<Location> regionCenter(@NotNull Region region, @NotNull World fallbackWorld) {
        BlockVector3 minimum = region.worldGuardRegion().getMinimumPoint();
        BlockVector3 maximum = region.worldGuardRegion().getMaximumPoint();

        World world = region.teleportFlagLocation().map(Location::getWorld).orElse(fallbackWorld);
        return Optional.ofNullable(world).map(center -> new Location(center,
                (minimum.x() + maximum.x()) / 2.0 + 0.5,
                (minimum.y() + maximum.y()) / 2.0,
                (minimum.z() + maximum.z()) / 2.0 + 0.5));
    }

    private @NotNull Optional<ProcessingGuideSettings> guideConfig() {
        try {
            return Optional.of(processingGuideConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    private @NotNull Optional<DirectionService> directionService() {
        try {
            return Optional.of(directionService.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
