package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Generic player notification delivery.
 * <p>
 * This is the delivery layer only — it knows nothing about why a message is being sent. Domain
 * services (e.g. {@link DetectiveNotificationService}) resolve their configurable templates and hand
 * the finished {@link Component} here, so every notification kind shares one online/offline pipeline:
 * an online player is messaged immediately, an offline one falls through to the
 * {@link OfflineMessageService}, which leaves it in their mailbox to read on their next login.
 * <p>
 * A {@code null} message is dropped silently; domain services use that to model notifications that
 * were disabled in config.
 */
public interface NotificationService {

    /**
     * Delivers a message to a single player: directly when online, otherwise through the offline
     * fallback.
     *
     * @param playerId the player to notify
     * @param message  the resolved message, or {@code null} to skip delivery entirely
     */
    void notify(@NotNull UUID playerId, @Nullable Component message);

    /**
     * Delivers a message to every online player holding the given permission. Broadcast only —
     * there is no offline delivery for announcements.
     *
     * @param permission the permission gating who receives the broadcast
     * @param message    the resolved message, or {@code null} to skip delivery entirely
     */
    void broadcast(@NotNull HomelandSecurityPermission permission, @Nullable Component message);
}