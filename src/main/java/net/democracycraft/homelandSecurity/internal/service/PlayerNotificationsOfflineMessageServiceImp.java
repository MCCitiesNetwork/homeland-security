package net.democracycraft.homelandSecurity.internal.service;

import io.github.md5sha256.playernotifications.api.NotificationService;
import io.github.md5sha256.playernotifications.api.NotificationTarget;
import io.github.md5sha256.playernotifications.api.TypedNotification;
import io.github.md5sha256.playernotifications.api.render.RenderableNotification;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.OfflineMessageService;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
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
    private static final String DATA_TYPE = "homelandsecurity";

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull NotificationService notifications;

    private PlayerNotificationsOfflineMessageServiceImp(
            @NotNull HomelandSecurity plugin,
            @NotNull NotificationService notifications) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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
     * @return the service, or null when PlayerNotifications is not installed
     */
    public static OfflineMessageService register(@NotNull HomelandSecurity plugin) {
        NotificationService notifications = plugin.getServer().getServicesManager()
                .load(NotificationService.class);
        if (notifications == null) {
            return null;
        }

        // registerJsonRenderable rather than registerJsonPayload: a payload registered with an
        // explicit processor wins dispatch and bypasses the recipient's preferences, which would
        // defeat the point of using this at all.
        notifications.registerJsonRenderable(
                DATA_TYPE,
                HomelandSecurityNotification.class,
                (payload, target) -> new RenderableNotification(
                        MINI_MESSAGE.deserialize(payload.title()),
                        MINI_MESSAGE.deserialize(payload.miniMessage())));

        return new PlayerNotificationsOfflineMessageServiceImp(plugin, notifications);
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

        try {
            notifications.enqueueNotification(new TypedNotification<>(
                    key,
                    Instant.now(),
                    null,
                    new NotificationTarget(List.of(recipientUniqueIdentifier)),
                    DATA_TYPE,
                    new HomelandSecurityNotification(
                            MINI_MESSAGE.serialize(Messages.of(MessageKeys.NOTIFICATION_INBOX_TITLE)),
                            MINI_MESSAGE.serialize(message)),
                    0), false);
            return true;
        } catch (RuntimeException failedToEnqueue) {
            // Best effort, exactly as the interface promises: a notification that cannot be stored
            // is not worth taking a caller down for.
            StyledLog.warn(plugin.getComponentLogger(), "Notifications",
                    "Could not enqueue a notification for " + recipientUniqueIdentifier + ": "
                            + failedToEnqueue.getMessage());
            return false;
        }
    }
}
