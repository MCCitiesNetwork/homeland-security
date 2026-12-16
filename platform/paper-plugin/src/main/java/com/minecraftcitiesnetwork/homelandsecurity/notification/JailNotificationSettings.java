package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * Message templates for jail notifications: prisoner-facing sentence events and officer-facing
 * refusals.
 * <p>
 * Every template is MiniMessage; a blank or missing template disables that notification entirely
 * (the getters are empty and the notification service skips delivery). Each template's
 * available placeholders are documented on its config key.
 */
@ConfigSerializable
public record JailNotificationSettings(
        @Setting("released-minimessage") @Required @NotNull String releasedMiniMessage,
        @Setting("exit-blocked-minimessage") @Required @NotNull String exitBlockedMiniMessage,
        @Setting("remaining-on-join-minimessage") @Required @NotNull String remainingOnJoinMiniMessage,
        @Setting("exit-bypassed-minimessage") @Required @NotNull String exitBypassedMiniMessage,
        @Setting("already-jailed-minimessage") @Required @NotNull String alreadyJailedMiniMessage,
        @Setting("sentence-reduced-minimessage") @Required @NotNull String sentenceReducedMiniMessage,
        @Setting("bail-paid-minimessage") @Required @NotNull String bailPaidMiniMessage,
        @Setting("belongings-confiscated-line") @Required @NotNull String belongingsConfiscatedLine,
        @Setting("jail-property-pickup-blocked-minimessage") @Required @NotNull String jailPropertyPickupBlockedMiniMessage,
        @Setting("jail-property-deposit-blocked-minimessage") @Required @NotNull String jailPropertyDepositBlockedMiniMessage,
        @Setting("belongings-returned-line") @Required @NotNull String belongingsReturnedLine,
        @Setting("belongings-forfeited-line") @Required @NotNull String belongingsForfeitedLine,
        @Setting("belongings-held-minimessage") @Required @NotNull String belongingsHeldMiniMessage,
        @Setting("processing-rights-minimessage") @Required @NotNull String processingRightsMiniMessage
) {

    /**
     * The charge sheet read to a suspect as processing custody begins.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getProcessingRightsNotification(@NotNull Map<String, String> placeholders) {
        return parse(processingRightsMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner released after serving their sentence.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getReleasedNotification(@NotNull Map<String, String> placeholders) {
        return parse(releasedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner freed because somebody paid their bail.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getBailPaidNotification(@NotNull Map<String, String> placeholders) {
        return parse(bailPaidMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner whose escape attempt was blocked.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getExitBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parse(exitBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a rejoining prisoner whose sentence resumed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getRemainingOnJoinNotification(@NotNull Map<String, String> placeholders) {
        return parse(remainingOnJoinMiniMessage, placeholders);
    }

    /**
     * Message for a player who left jail through the bypass permission.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getExitBypassedNotification(@NotNull Map<String, String> placeholders) {
        return parse(exitBypassedMiniMessage, placeholders);
    }

    /**
     * Message for an officer whose target is already serving and cannot be re-jailed.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getAlreadyJailedNotification(@NotNull Map<String, String> placeholders) {
        return parse(alreadyJailedMiniMessage, placeholders);
    }

    /**
     * The same message as {@link #getAlreadyJailedNotification}, without the chat prefix, for the line a
     * dialog shows when the jail refused the same officer.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> alreadyJailedLine(@NotNull Map<String, String> placeholders) {
        return parse(Messages.withoutLeadingPrefix(alreadyJailedMiniMessage), placeholders);
    }

    /**
     * Action-bar line for a prisoner whose sentence was reduced by mining in the jail mine.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getSentenceReducedNotification(@NotNull Map<String, String> placeholders) {
        return parse(sentenceReducedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner whose belongings were taken as their sentence began.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getBelongingsConfiscatedNotification(@NotNull Map<String, String> placeholders) {
        return parse(belongingsConfiscatedLine, placeholders);
    }

    /**
     * Message for a freed prisoner handed their belongings back.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getBelongingsReturnedNotification(@NotNull Map<String, String> placeholders) {
        return parse(belongingsReturnedLine, placeholders);
    }

    /**
     * Action-bar line for somebody refused an item that belongs to a prison sentence.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getJailPropertyPickupBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parse(jailPropertyPickupBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a prisoner refused a container the outside could reach.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getJailPropertyDepositBlockedNotification(@NotNull Map<String, String> placeholders) {
        return parse(jailPropertyDepositBlockedMiniMessage, placeholders);
    }

    /**
     * Message for a recaptured fugitive relieved of what they were carrying at large.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getBelongingsForfeitedNotification(@NotNull Map<String, String> placeholders) {
        return parse(belongingsForfeitedLine, placeholders);
    }

    /**
     * Message for a freed prisoner whose belongings the vault could not hand back.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, empty if this notification is disabled
     */
    public @NotNull Optional<Component> getBelongingsHeldNotification(@NotNull Map<String, String> placeholders) {
        return parse(belongingsHeldMiniMessage, placeholders);
    }

    /**
     * Resolves a template, treating a blank template as "disabled".
     */
    private static @NotNull Optional<Component> parse(@NotNull String miniMessage, @NotNull Map<String, String> placeholders) {
        if (miniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(miniMessage, placeholders));
    }
}
