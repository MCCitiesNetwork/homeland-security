package com.minecraftcitiesnetwork.homelandsecurity.notification;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.OfflineMessageService;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.ess3.api.IEssentials;
import net.ess3.api.IUser;
import net.essentialsx.api.v2.services.mail.MailSender;
import net.essentialsx.api.v2.services.mail.MailService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * {@link OfflineMessageService} that leaves missed notifications in the recipient's EssentialsX
 * mailbox, so they read them with {@code /mail read} on their next login.
 * <p>
 * EssentialsX stores mail as a plain string, so the message is flattened to legacy color codes on
 * the way out; anything a component can carry beyond color and style (hovers, click actions) is
 * lost, which is why this is a fallback and not a delivery channel features may depend on.
 * <p>
 * This class must only be constructed when EssentialsX is actually installed - it is what keeps the
 * {@code net.ess3} and {@code net.essentialsx} classes off the class path of servers running
 * without it.
 */
public class EssentialsOfflineMessageServiceImp implements OfflineMessageService {

    private static final @NotNull String ESSENTIALS_PLUGIN_NAME = "Essentials";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;

    /** Who the mail appears to come from. */
    private final @NotNull MailSender sender;

    public EssentialsOfflineMessageServiceImp(@NotNull Plugin plugin, @NotNull Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.sender = new PluginMailSender(plugin.getName());
    }

    @Override
    public boolean isAvailable() {
        return mailService().isPresent() && essentials().isPresent();
    }

    @Override
    public boolean send(@NotNull UUID recipientUniqueIdentifier, @NotNull Component message) {
        Objects.requireNonNull(recipientUniqueIdentifier, "recipientUniqueIdentifier");
        Objects.requireNonNull(message, "message");

        return mailService()
                .flatMap(mailService -> essentials()
                        .map(essentials -> leave(mailService, essentials, recipientUniqueIdentifier, message)))
                .orElse(false);
    }

    private boolean leave(@NotNull MailService mailService,
                          @NotNull IEssentials essentials,
                          @NotNull UUID recipientUniqueIdentifier,
                          @NotNull Component message) {
        String serialized = LegacyComponentSerializer.legacySection().serialize(message);
        if (serialized.isBlank()) {
            return false;
        }

        if (plugin.getServer().isPrimaryThread()) {
            return deliver(mailService, essentials, recipientUniqueIdentifier, serialized);
        }

        // Writing mail touches EssentialsX user data, so it is done on the main thread. Notifications
        // are fire and forget, so the caller is told the message was handed over rather than waiting
        // for the hop to complete.
        if (!plugin.isEnabled()) {
            return false;
        }
        plugin.getServer().getScheduler().runTask(plugin,
                () -> deliver(mailService, essentials, recipientUniqueIdentifier, serialized));
        return true;
    }

    /**
     * Writes the mail. Always called on the main thread.
     */
    private boolean deliver(@NotNull MailService mailService,
                            @NotNull IEssentials essentials,
                            @NotNull UUID recipientUniqueIdentifier,
                            @NotNull String message) {
        try {
            // Null for anyone EssentialsX has never seen, which is nobody this plugin notifies -
            // every recipient has played here - but a wiped userdata folder would produce it.
            IUser recipient = essentials.getUser(recipientUniqueIdentifier);
            if (recipient == null) {
                return false;
            }

            mailService.sendMail(recipient, sender, message);
            return true;
        } catch (RuntimeException failure) {
            StyledLog.error(logger, "Mail",
                    "Could not leave mail for " + recipientUniqueIdentifier, failure);
            return false;
        }
    }

    /**
     * Gets the mail service EssentialsX registers with the services manager, or empty when it is not
     * registered (an EssentialsX too old to expose the API, or one that failed to enable).
     */
    private @NotNull Optional<MailService> mailService() {
        RegisteredServiceProvider<MailService> registration =
                plugin.getServer().getServicesManager().getRegistration(MailService.class);
        return registration == null ? Optional.empty() : Optional.ofNullable(registration.getProvider());
    }

    /**
     * Gets EssentialsX itself, needed to turn a UUID into the user the mail is addressed to.
     */
    private @NotNull Optional<IEssentials> essentials() {
        Plugin essentials = plugin.getServer().getPluginManager().getPlugin(ESSENTIALS_PLUGIN_NAME);
        return essentials instanceof IEssentials api && essentials.isEnabled() ? Optional.of(api) : Optional.empty();
    }

    /**
     * Names this plugin as the sender of the mail. EssentialsX only reads a name and a UUID off a
     * sender, and a null UUID is how it models senders that are not players.
     */
    private record PluginMailSender(@NotNull String name) implements MailSender {

        @Override
        public @NotNull String getName() {
            return name;
        }

        @Override
        public @Nullable UUID getUUID() {
            return null;
        }
    }
}
