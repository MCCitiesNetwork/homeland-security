package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.notification.OfficerNotificationConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedLevelChangedEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Tells officers on duty who is wanted, and when one of them turns up.
 * <p>
 * Two moments, because they are the two an officer can act on: somebody becoming wanted while the
 * shift is running, and somebody already wanted coming online. A level that merely rises - 2 to 3 -
 * is not one of them; the officer already knows about that player, and a line per charge filed
 * would train them to ignore the ones that matter.
 */
public class WantedAlertListener implements Listener {

    private final HomelandSecurity plugin;

    public WantedAlertListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Announces somebody becoming wanted who was not before.
     * <p>
     * On {@link WantedLevelChangedEvent}, the single wanted mutation path, so it fires however the
     * level got there - a filed charge, a solved case, an admin command.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWantedLevelChanged(@NotNull WantedLevelChangedEvent event) {
        OfficerNotificationConfig config = config();
        if (config == null) {
            return;
        }

        int previous = event.getWantedLevelChange().previousWantedLevel();
        int current = event.getWantedLevelChange().newWantedLevel();
        if (previous > 0 || current <= 0) {
            return;
        }

        Map<String, String> placeholders = placeholders(event.getPlayerUniqueIdentifier(), current);
        String reason = event.getWantedLevelChange().reason();
        placeholders.put("%reason%", reason == null || reason.isBlank() ? "no reason given" : reason);

        broadcast(config.getPlayerWantedNotification(placeholders));
    }

    /**
     * Announces a wanted player coming online.
     * <p>
     * The record is fetched rather than read from cache: a player who has just joined has not
     * necessarily had theirs loaded, and unlike cancelling a teleport there is nothing here that
     * cannot wait a moment for the answer.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        if (config() == null) {
            return;
        }

        Player joining = event.getPlayer();
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(joining.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    OfficerNotificationConfig config = config();
                    // Re-read on the main thread: a lookup that went to the database may land after
                    // the player left again, or after a reload swapped the config out.
                    if (config == null || !joining.isOnline() || record.getWantedLevel() <= 0) {
                        return;
                    }

                    broadcast(config.getWantedPlayerJoinedNotification(
                            placeholders(joining.getUniqueId(), record.getWantedLevel())));
                }));
    }

    private void broadcast(@Nullable Component message) {
        plugin.getOfficerNotificationService().broadcast(HomelandSecurityPermission.OFFICER, message);
    }

    private @NotNull Map<String, String> placeholders(@NotNull UUID playerId, int wantedLevel) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player%", PlayerNames.displayName(playerId));
        placeholders.put("%wanted_level%", String.valueOf(wantedLevel));
        return placeholders;
    }

    private @Nullable OfficerNotificationConfig config() {
        try {
            return plugin.getOfficerNotificationConfig();
        } catch (IllegalStateException notLoaded) {
            return null;
        }
    }
}
