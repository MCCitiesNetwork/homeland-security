package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * Keeps wanted criminals out of the worlds they are not allowed to run to.
 * <p>
 * Entry is refused, and anyone found inside one is ejected - on joining there, or on becoming
 * wanted while standing in it. Refusing journeys alone would be walked around by logging out, or by
 * arriving first and earning the wanted level afterwards.
 *
 * <h2>Two events, not one</h2>
 * {@link PlayerPortalEvent} extends {@link PlayerTeleportEvent} but declares its own handler list,
 * so a listener registered for the parent never sees it. Both are handled here, or a nether portal
 * would walk straight through the rule that a command teleport is stopped by.
 *
 * <h2>Answered from the cache, on purpose</h2>
 * Cancelling a teleport is decided inside the event: a wanted level fetched from the database
 * arrives a tick later, by which time the player has already gone. The record is warmed on join so
 * that it is there when it is needed, and a miss lets the teleport through rather than holding
 * somebody still for a lookup - a rule that occasionally fails open is better than one that stops
 * people moving for reasons it cannot yet explain.
 */
public final class WantedWorldBlacklistListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull Supplier<WantedWorldsConfig> wantedWorldsConfig;

    public WantedWorldBlacklistListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<WantedWorldsConfig> wantedWorldsConfig) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.playerRecordManager = playerRecordManager;
        this.wantedWorldsConfig = wantedWorldsConfig;
    }

    /**
     * Loads the criminal record so the teleport handlers have something to read, and ejects anyone
     * who logged out somewhere they are no longer allowed to be.
     * <p>
     * Nothing else warms the record: it is otherwise fetched only when a screen or a jailing asks
     * for one, so without this the very players the rule is about - never jailed, never inspected -
     * would be the ones it could not answer for.
     * <p>
     * Logging out is the obvious way round a rule that only stops journeys, so the check is made
     * again on the way back in.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (!config().isEnabled()) {
            return;
        }

        Player player = event.getPlayer();
        playerRecordManager.get().getOrCreateCriminalRecord(player.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () ->
                        ejectIfStranded(player, record.wantedLevel())));
    }

    /**
     * Ejects somebody who became wanted while standing somewhere they may not be.
     * <p>
     * The other half of the rule: refusing entry alone would let anyone earn a wanted level after
     * arriving and simply stay. Fired however the level got there, because
     * {@link WantedLevelChangedEvent} is the single wanted mutation path.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        if (!config().isEnabled()) {
            return;
        }

        Player player = plugin.getServer().getPlayer(event.playerUniqueIdentifier());
        if (player != null) {
            ejectIfStranded(player, event.wantedLevelChange().newWantedLevel());
        }
    }

    /**
     * Sends the player out of a world they may not be in, when one is configured to send them to.
     * <p>
     * Nothing happens without an ejection world: leaving somebody where they are is a better answer
     * than inventing a destination for them.
     */
    private void ejectIfStranded(@NotNull Player player, int wantedLevel) {
        if (!player.isOnline()) {
            return;
        }

        WantedWorldsConfig config = config();
        if (!config.isBlocked(player.getWorld(), wantedLevel)) {
            return;
        }

        Optional<World> ejection = config.ejectionWorld(plugin.getServer());
        if (ejection.isEmpty()) {
            config.ejectionWorldName().ifPresent(configured -> StyledLog.warn(logger, "Wanted",
                    "Cannot eject " + player.getName() + " from " + player.getWorld().getName()
                            + ": no world named '" + configured + "'."));
            return;
        }
        World destination = ejection.orElseThrow();

        // Through the plugin's own teleport, so the custody guards read it as ours rather than as
        // somebody's /home out of a jail.
        PluginTeleport.perform(player, destination.getSpawnLocation());

        Messages.send(player, MessageKeys.WANTED_WORLD_EJECTED,
                Messages.value("world", destination.getName()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(@NotNull PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to != null && refuse(event.getPlayer(), event.getFrom(), to)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(@NotNull PlayerPortalEvent event) {
        Location to = event.getTo();
        if (to != null && refuse(event.getPlayer(), event.getFrom(), to)) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether this journey is refused, telling the player why when it is.
     * <p>
     * Only a crossing between worlds is judged - moving around inside a blacklisted world is not
     * this rule's business, and getting out of one never is.
     * <p>
     * The plugin's own teleports carry a pass, so an ejection cannot be cancelled by the very rule
     * that ordered it: a misconfiguration naming a blacklisted world as the ejection world would
     * otherwise strand the player in a refusal it keeps issuing.
     */
    private boolean refuse(@NotNull Player player, @NotNull Location from, @NotNull Location to) {
        WantedWorldsConfig config = config();
        World destination = to.getWorld();
        if (!config.isEnabled() || destination == null || destination.equals(from.getWorld())
                || PluginTeleport.isPerforming(player.getUniqueId())) {
            return false;
        }

        int wantedLevel = cachedWantedLevel(player);
        if (!config.isBlocked(destination, wantedLevel)) {
            return false;
        }

        // A cancelled teleport with nothing said reads as a broken command.
        Messages.send(player, MessageKeys.WANTED_WORLD_BLACKLISTED,
                Messages.value("world", destination.getName()),
                Messages.value("wanted_level", String.valueOf(wantedLevel)));
        return true;
    }

    /** Zero when no record is loaded, which lets the journey through. */
    private int cachedWantedLevel(@NotNull Player player) {
        return playerRecordManager.get()
                .getCachedCriminalRecord(player.getUniqueId())
                .map(CriminalRecord::wantedLevel)
                .orElse(0);
    }

    private @NotNull WantedWorldsConfig config() {
        return wantedWorldsConfig.get();
    }
}
