package com.minecraftcitiesnetwork.homelandsecurity.api.notification;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Delivers a message to a player who is not on the server to receive it.
 * <p>
 * This is the tail of the notification pipeline: {@link NotificationService#notify} sends directly
 * to online players and drops everything else here, so a prisoner who is released or a detective
 * whose case moves while they are away still learns about it on their next login.
 * <p>
 * Delivery is best effort. A server with no mail plugin connected simply drops the message, which
 * is why nothing important may depend on it arriving.
 */
public interface OfflineMessageService {

    /**
     * Whether messages for offline players can currently be delivered.
     *
     * @return true when a delivery backend is connected
     */
    boolean isAvailable();

    /**
     * Delivers a message to an offline player.
     *
     * @param recipientUniqueIdentifier the player the message was meant for
     * @param message                   the message to deliver
     * @return true when the message was handed to the delivery backend; false when it was dropped,
     *         for example because nothing is connected or the recipient has never been seen
     */
    boolean send(@NotNull UUID recipientUniqueIdentifier, @NotNull Component message);
}
