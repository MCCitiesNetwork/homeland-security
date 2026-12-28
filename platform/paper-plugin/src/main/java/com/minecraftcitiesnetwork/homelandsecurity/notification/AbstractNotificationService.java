package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.NotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Base class for every notification service.
 * <p>
 * Owns the delivery pipeline so that domain services (detectives today, officers or victims
 * tomorrow) only resolve their own message templates and inherit delivery — including the offline
 * fallback, which therefore only ever has to be implemented once, here.
 */
public abstract class AbstractNotificationService implements NotificationService {

    protected final @NotNull Plugin plugin;
    protected final @NotNull Supplier<OfflineMessageService> offlineMessageService;

    protected AbstractNotificationService(@NotNull Plugin plugin, @NotNull Supplier<OfflineMessageService> offlineMessageService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.offlineMessageService = offlineMessageService;
    }

    @Override
    public void notify(@NotNull UUID playerId, @NotNull Component message) {
        Objects.requireNonNull(message, "message");
        Player player = plugin.getServer().getPlayer(playerId);
        if (player != null) {
            player.sendMessage(message);
            return;
        }

        notifyOffline(playerId, message);
    }

    /**
     * Delivery for a line that belongs over the hotbar rather than in chat: a small confirmation
     * earned over and over - a mining credit, a counter ticking down - which as a message would
     * push a player's actual conversation off the screen to say nothing new each time.
     * <p>
     * Nothing is kept for an offline player, and there is no mailbox fallback. An action bar is
     * gone in a couple of seconds and only reads as true at the moment it is earned; the same line
     * arriving at next login would be a lie about a sentence that has moved on.
     *
     * @param playerId the player to show it to; skipped when they are not online
     * @param message  the resolved line
     */
    protected void notifyActionBar(@NotNull UUID playerId, @NotNull Component message) {
        Player player = plugin.getServer().getPlayer(playerId);
        if (player == null) {
            return;
        }
        player.sendActionBar(message);
    }

    @Override
    public void broadcast(@NotNull HomelandSecurityPermission permission, @NotNull Component message) {
        broadcast(permission, _ -> true, message);
    }

    @Override
    public void broadcast(@NotNull HomelandSecurityPermission permission, @NotNull Predicate<Player> readers, @NotNull Component message) {
        Objects.requireNonNull(message, "message");
        // Straight to the people who are here. This was routed through the notification backend so
        // that each reader got it however they preferred, but that backend is a queue: notifications
        // are enqueued and later resolved, and nothing pushed one to somebody already online - so a
        // broadcast that reported success reached nobody at the moment it mattered. A live alert to
        // officers on duty is worth nothing later, which is the same reason it cannot go through a
        // queue.
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (permission.has(player) && readers.test(player)) {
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
        offlineMessageService.get().send(playerId, message);
    }
}