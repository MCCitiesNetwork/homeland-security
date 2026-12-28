package com.minecraftcitiesnetwork.homelandsecurity.api.notification;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * Generic player notification delivery.
 * <p>
 * This is the delivery layer only — it knows nothing about why a message is being sent. Domain
 * services (e.g. {@link DetectiveNotificationService}) resolve their configurable templates and hand
 * the finished {@link Component} here, so every notification kind shares one online/offline pipeline:
 * an online player is messaged immediately, an offline one falls through to the
 * {@link OfflineMessageService}, which leaves it in their mailbox to read on their next login.
 * <p>
 * A notification that is switched off in config sends nothing: the domain service that resolves the
 * template does not call here at all.
 */
public interface NotificationService {

    /**
     * Delivers a message to a single player: directly when online, otherwise through the offline
     * fallback.
     *
     * @param playerId the player to notify
     * @param message  the resolved message
     */
    void notify(@NotNull UUID playerId, @NotNull Component message);

    /**
     * Delivers a message to every online player holding the given permission. Broadcast only —
     * there is no offline delivery for announcements.
     *
     * @param permission the permission gating who receives the broadcast
     * @param message    the resolved message
     */
    void broadcast(@NotNull HomelandSecurityPermission permission, @NotNull Component message);

    /**
     * {@link #broadcast(HomelandSecurityPermission, Component)}, only to those {@code readers} accepts:
     * for a line about a player whom some of them may not know to be online.
     *
     * @param permission the permission gating who receives the broadcast
     * @param readers    which of the players holding it are sent the line
     * @param message    the resolved message
     */
    void broadcast(@NotNull HomelandSecurityPermission permission, @NotNull Predicate<Player> readers, @NotNull Component message);
}