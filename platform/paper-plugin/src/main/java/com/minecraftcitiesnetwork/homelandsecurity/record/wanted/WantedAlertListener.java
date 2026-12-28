package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.NotificationService;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Tells officers on duty who is wanted, and when one of them turns up.
 * <p>
 * Two moments, because they are the two an officer can act on: somebody becoming wanted while the
 * shift is running, and somebody already wanted coming online. A level that merely rises - 2 to 3 -
 * is not one of them; the officer already knows about that player, and a line per charge filed
 * would train them to ignore the ones that matter.
 */
public final class WantedAlertListener implements Listener {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull Supplier<NotificationService> officerNotificationService;
    private final @NotNull Supplier<OfficerNotificationSettings> officerNotificationConfig;
    private final @NotNull EventPublisher events;
    private final @NotNull Visibility visibility;

    public WantedAlertListener(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<NotificationService> officerNotificationService, @NotNull Supplier<OfficerNotificationSettings> officerNotificationConfig,
            @NotNull EventPublisher events, @NotNull Visibility visibility) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.playerRecordManager = playerRecordManager;
        this.officerNotificationService = officerNotificationService;
        this.officerNotificationConfig = officerNotificationConfig;
        this.events = Objects.requireNonNull(events, "events");
        this.visibility = Objects.requireNonNull(visibility, "visibility");
    }

    /**
     * Announces somebody becoming wanted who was not before.
     * <p>
     * On {@link WantedLevelChangedEvent}, the single wanted mutation path, so it fires however the
     * level got there - a filed charge, a solved case, an admin command.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        Optional<OfficerNotificationSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        OfficerNotificationSettings config = loaded.orElseThrow();

        int previous = event.wantedLevelChange().previousWantedLevel();
        int current = event.wantedLevelChange().newWantedLevel();
        if (previous > 0 || current <= 0) {
            return;
        }

        Map<String, String> placeholders = placeholders(event.playerUniqueIdentifier(), current);
        placeholders.put("%reason%", event.wantedLevelChange().reason().filter(reason -> !reason.isBlank()).orElse("no reason given"));

        config.getPlayerWantedNotification(placeholders).ifPresent(this::broadcast);
    }

    /**
     * Announces a wanted player coming online, to the officers who may know that they did.
     * <p>
     * The record is fetched rather than read from cache: a player who has just joined has not
     * necessarily had theirs loaded, and unlike cancelling a teleport there is nothing here that
     * cannot wait a moment for the answer.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        Player joining = event.getPlayer();
        playerRecordManager.get().getOrCreateCriminalRecord(joining.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    // Re-read on the main thread: a lookup that went to the database may land after
                    // the player left again.
                    if (!joining.isOnline() || record.wantedLevel() <= 0) {
                        return;
                    }

                    // The event goes out whether or not officers are told: the officer line is one
                    // listener's choice, and switching it off must not silence the others.
                    // Not for a hidden player, though: a Discord channel has no viewer to ask about.
                    if (!visibility.isHidden(joining.getUniqueId())) {
                        events.publish(new WantedPlayerJoinedEvent(joining, record.wantedLevel()));
                    }

                    // Re-read as well: a reload may have swapped the config out while the lookup ran.
                    config().flatMap(config -> config.getWantedPlayerJoinedNotification(
                                    placeholders(joining.getUniqueId(), record.wantedLevel())))
                            .ifPresent(message -> officerNotificationService.get().broadcast(HomelandSecurityPermission.OFFICER,
                                    officer -> visibility.canSee(officer, joining), message));
                }))
                .exceptionally(throwable -> {
                    // Said out loud: a failed lookup here publishes nothing, so the officer line and
                    // every webhook listening for a wanted player coming online would stay silent
                    // with no trace of why.
                    StyledLog.warn(logger, "Wanted", "Could not read the criminal record of " + joining.getName()
                                    + " when they joined, so nobody was told a wanted player came online", throwable);
                    return null;
                });
    }

    private void broadcast(@NotNull Component message) {
        officerNotificationService.get().broadcast(HomelandSecurityPermission.OFFICER, message);
    }

    private @NotNull Map<String, String> placeholders(@NotNull UUID playerId, int wantedLevel) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player%", PlayerNames.displayName(playerId));
        placeholders.put("%wanted_level%", String.valueOf(wantedLevel));
        return placeholders;
    }

    private @NotNull Optional<OfficerNotificationSettings> config() {
        try {
            return Optional.of(officerNotificationConfig.get());
        } catch (IllegalStateException notLoaded) {
            return Optional.empty();
        }
    }
}
