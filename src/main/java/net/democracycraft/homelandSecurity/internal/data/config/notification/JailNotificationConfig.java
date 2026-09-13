package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Message templates for jail notifications: prisoner-facing sentence events and officer-facing
 * refusals.
 * <p>
 * Every template is MiniMessage; a blank or missing template disables that notification entirely
 * (the getters return {@code null} and the notification service skips delivery). Each template's
 * available placeholders are documented on its config key.
 */
@ConfigSerializable
public record JailNotificationConfig(
        @Setting("released-minimessage") String releasedMiniMessage,
        @Setting("exit-blocked-minimessage") String exitBlockedMiniMessage,
        @Setting("remaining-on-join-minimessage") String remainingOnJoinMiniMessage,
        @Setting("exit-bypassed-minimessage") String exitBypassedMiniMessage,
        @Setting("already-jailed-minimessage") String alreadyJailedMiniMessage,
        @Setting("sentence-reduced-minimessage") String sentenceReducedMiniMessage,
        @Setting("bail-paid-minimessage") String bailPaidMiniMessage,
        @Setting("belongings-confiscated-minimessage") String belongingsConfiscatedMiniMessage,
        @Setting("jail-property-pickup-blocked-minimessage") String jailPropertyPickupBlockedMiniMessage,
        @Setting("jail-property-deposit-blocked-minimessage") String jailPropertyDepositBlockedMiniMessage,
        @Setting("belongings-returned-minimessage") String belongingsReturnedMiniMessage,
        @Setting("belongings-forfeited-minimessage") String belongingsForfeitedMiniMessage,
        @Setting("belongings-held-minimessage") String belongingsHeldMiniMessage,
        @Setting("processing-rights-minimessage") String processingRightsMiniMessage
) {

    /**
     * The charge sheet read to a suspect as processing custody begins.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getProcessingRightsNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(processingRightsMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner released after serving their sentence.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getReleasedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(releasedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner freed because somebody paid their bail.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getBailPaidNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(bailPaidMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner whose escape attempt was blocked.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getExitBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(exitBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a rejoining prisoner whose sentence resumed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getRemainingOnJoinNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(remainingOnJoinMiniMessage, placeholders);
    }

    /**
     * Message for a player who left jail through the bypass permission.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getExitBypassedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(exitBypassedMiniMessage, placeholders);
    }

    /**
     * Message for an officer whose target is already serving and cannot be re-jailed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getAlreadyJailedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(alreadyJailedMiniMessage, placeholders);
    }

    /**
     * Action-bar line for a prisoner whose sentence was reduced by mining in the jail mine.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getSentenceReducedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(sentenceReducedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner whose belongings were taken as their sentence began.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getBelongingsConfiscatedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(belongingsConfiscatedMiniMessage, placeholders);
    }

    /**
     * Message for a freed prisoner handed their belongings back.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getBelongingsReturnedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(belongingsReturnedMiniMessage, placeholders);
    }

    /**
     * Action-bar line for somebody refused an item that belongs to a prison sentence.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getJailPropertyPickupBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(jailPropertyPickupBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner refused a container the outside could reach.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getJailPropertyDepositBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(jailPropertyDepositBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a recaptured fugitive relieved of what they were carrying at large.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getBelongingsForfeitedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(belongingsForfeitedMiniMessage, placeholders);
    }

    /**
     * Message for a freed prisoner whose belongings the vault could not hand back.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getBelongingsHeldNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(belongingsHeldMiniMessage, placeholders);
    }

    /**
     * Resolves a template, treating blank or missing (null) templates as "disabled".
     */
    private static @Nullable Component parseOrNull(@Nullable String miniMessage, @NotNull Map<String, String> placeholders) {
        if (miniMessage == null || miniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(miniMessage, placeholders);
    }
}
