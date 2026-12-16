package com.minecraftcitiesnetwork.homelandsecurity.notification;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import io.github.md5sha256.playernotifications.api.NotificationService;
import io.github.md5sha256.playernotifications.api.NotificationTarget;
import io.github.md5sha256.playernotifications.api.TypedNotification;
import io.github.md5sha256.playernotifications.api.render.RenderableNotification;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * {@link OfflineMessageService} backed by the network's PlayerNotifications plugin.
 * <p>
 * Where the EssentialsX fallback drops a message into a mailbox and forgets it, this hands the
 * notification to a service that keeps it: it stays in the recipient's inbox until they dismiss it,
 * and reaches them over whichever medium they have chosen - chat, a dialog, Essentials mail, a
 * Discord DM. Which of those is a matter of the recipient's preferences and which delivery modules
 * the server has installed, none of which is this plugin's business.
 * <p>
 * A notification is pushed as it is stored, not left for the recipient's next join. Everything sent
 * here is for a player who is offline, so that reaches a player with Discord linked at once, and
 * anybody else when they join.
 * <p>
 * Registered through {@link #register}, which is also what makes this safe to reference on a server
 * without PlayerNotifications: the class is only loaded once the service has been found.
 *
 * <h2>Why the message is stored as MiniMessage</h2>
 * A renderer runs when the notification is read, which can be days after it was sent, so it must be
 * able to rebuild the message from what was stored. Everything here is already a resolved
 * {@link Component} by the time it arrives - the case is named, the reason is filled in - so it is
 * serialised as MiniMessage and parsed back. Storing the text as it read at send time is also the
 * more truthful record: a case that has since been renamed still says what the detective was told.
 */
public class PlayerNotificationsOfflineMessageServiceImp implements OfflineMessageService {

    /** The data type this plugin's notifications are stored under. */
    private static final @NotNull String DATA_TYPE = "homelandsecurity";

    private static final @NotNull MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull NotificationService notifications;

    private PlayerNotificationsOfflineMessageServiceImp(
            @NotNull Plugin plugin, @NotNull Logger logger,
            @NotNull NotificationService notifications) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.notifications = Objects.requireNonNull(notifications, "notifications");
    }

    /**
     * What one of this plugin's notifications keeps in the inbox.
     *
     * @param title       the heading a reader sees in their inbox, as MiniMessage
     * @param miniMessage the message itself, as MiniMessage
     */
    public record HomelandSecurityNotification(@NotNull String title, @NotNull String miniMessage) {
    }

    /**
     * Builds the service if PlayerNotifications is running, registering this plugin's payload type
     * and its renderer.
     *
     * @return the service, or empty when PlayerNotifications is not installed
     */
    public static @NotNull Optional<OfflineMessageService> register(@NotNull Plugin plugin) {
        NotificationService notifications = plugin.getServer().getServicesManager()
                .load(NotificationService.class);
        if (notifications == null) {
            return Optional.empty();
        }

        // registerJsonRenderable rather than registerJsonPayload: a payload registered with an
        // explicit processor wins dispatch and bypasses the recipient's preferences, which would
        // defeat the point of using this at all.
        notifications.registerJsonRenderable(
                DATA_TYPE,
                HomelandSecurityNotification.class,
                (payload, _) -> new RenderableNotification(
                        MINI_MESSAGE.deserialize(payload.title()),
                        MINI_MESSAGE.deserialize(payload.miniMessage())));

        return Optional.of(new PlayerNotificationsOfflineMessageServiceImp(plugin, plugin.getLogger(), notifications));
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean send(@NotNull UUID recipientUniqueIdentifier, @NotNull Component message) {
        // Every notification is its own entry rather than overwriting a previous one: two cases
        // going cold while a detective is away are two things they need to read, not one.
        String key = DATA_TYPE + ":" + recipientUniqueIdentifier + ":" + UUID.randomUUID();

        TypedNotification<HomelandSecurityNotification> notification = new TypedNotification<>(
                key,
                Instant.now(),
                null,
                new NotificationTarget(List.of(recipientUniqueIdentifier)),
                DATA_TYPE,
                new HomelandSecurityNotification(
                        MINI_MESSAGE.serialize(Messages.of(MessageKeys.NOTIFICATION_INBOX_TITLE)),
                        MINI_MESSAGE.serialize(message)),
                0);

        try {
            // Stored, then pushed now. The recipient is offline, so nothing in game reaches them,
            // and a player with Discord linked gets it as a DM at once. One no medium reached stays
            // unread and is pushed when they next join, as it always was. Both the store and the
            // push run off this thread, and a failure of either arrives through the future.
            notifications.enqueueAndDeliver(notification, false).whenComplete((_, failure) -> {
                if (failure != null) {
                    warn(recipientUniqueIdentifier, Failures.unwrap(failure));
                }
            });
            return true;
        } catch (RuntimeException failedToEnqueue) {
            // Best effort, exactly as the interface promises: a notification that cannot be stored
            // is not worth taking a caller down for.
            warn(recipientUniqueIdentifier, failedToEnqueue);
            return false;
        }
    }

    private void warn(@NotNull UUID recipientUniqueIdentifier, @NotNull Throwable failure) {
        StyledLog.warn(logger, "Notifications",
                "Could not send a notification to " + recipientUniqueIdentifier, failure);
    }
}
