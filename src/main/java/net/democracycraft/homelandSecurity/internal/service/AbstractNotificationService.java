package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.NotificationService;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Base class for every notification service.
 * <p>
 * Owns the delivery pipeline so that domain services (detectives today, officers or victims
 * tomorrow) only resolve their own message templates and inherit delivery — including the offline
 * fallback, which therefore only ever has to be implemented once, here.
 */
public abstract class AbstractNotificationService implements NotificationService {

    protected final @NotNull HomelandSecurity plugin;

    protected AbstractNotificationService(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void notify(@NotNull UUID playerId, @Nullable Component message) {
        if (message == null) {
            return;
        }

        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null) {
            player.sendMessage(message);
            return;
        }

        notifyOffline(playerId, message);
    }

    @Override
    public void broadcast(@NotNull HomelandSecurityPermission permission, @Nullable Component message) {
        if (message == null) {
            return;
        }

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (permission.has(player)) {
                player.sendMessage(message);
            }
        }
    }

    /**
     * Fallback for players who are offline when a notification is issued: the message is left in
     * their mailbox, so they read it on their next login instead of never learning about it.
     * <p>
     * Best effort by design. A server with no mail plugin connected drops the message, exactly as
     * this did before mail was wired in, so nothing may depend on it arriving. Because every
     * notification service inherits this, that decision only lives here.
     *
     * @param playerId the offline player the message was meant for
     * @param message  the resolved message that could not be delivered directly
     */
    protected void notifyOffline(@NotNull UUID playerId, @NotNull Component message) {
        plugin.getOfflineMessageService().send(playerId, message);
    }
}