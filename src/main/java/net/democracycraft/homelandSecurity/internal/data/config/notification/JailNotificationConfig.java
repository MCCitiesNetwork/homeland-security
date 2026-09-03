package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedJailNotificationConfig")
public class JailNotificationConfig {

    @ConfigValue(fieldName = "released-minimessage", comment = "Sent to a prisoner when their sentence is served. Placeholders: %jail_name%, %reason%. Leave empty to disable.")
    private final String releasedMiniMessage;

    @ConfigValue(fieldName = "exit-blocked-minimessage", comment = "Sent to a prisoner whose escape attempt was blocked. Placeholders: %cause%, %remaining_time%. Leave empty to disable.")
    private final String exitBlockedMiniMessage;

    @ConfigValue(fieldName = "remaining-on-join-minimessage", comment = "Sent to a prisoner when they rejoin and their sentence resumes. Placeholders: %remaining_time%, %jail_name%. Leave empty to disable.")
    private final String remainingOnJoinMiniMessage;

    @ConfigValue(fieldName = "exit-bypassed-minimessage", comment = "Sent to a player who left jail through the bypass permission, so accidental bypasses are visible. Placeholders: %cause%. Leave empty to disable.")
    private final String exitBypassedMiniMessage;

    @ConfigValue(fieldName = "already-jailed-minimessage", comment = "Sent to an officer trying to jail a player who is already serving and is not a fugitive. Placeholders: %player_name%. Leave empty to disable.")
    private final String alreadyJailedMiniMessage;

    @ConfigValue(fieldName = "sentence-reduced-minimessage", comment = "Shown over the hotbar, not in chat: a prisoner earns this every few seconds and chat would be unusable. One short line, and no <prefix> - the action bar has room for the numbers and little else. Placeholders: %reduced_time%, %remaining_time%, %block%. Leave empty to disable.")
    private final String sentenceReducedMiniMessage;

    @ConfigValue(fieldName = "bail-paid-minimessage", comment = "Sent to a prisoner when somebody pays their bail and they walk free. Placeholders: %payer_name%, %amount%, %jail_name%. Leave empty to disable.")
    private final String bailPaidMiniMessage;

    @ConfigValue(fieldName = "belongings-confiscated-minimessage", comment = "Sent to a prisoner when jailing takes what they were carrying. Placeholders: %item_count%. Leave empty to disable.")
    private final String belongingsConfiscatedMiniMessage;

    @ConfigValue(fieldName = "jail-property-pickup-blocked-minimessage", comment = "Shown over the hotbar when somebody tries to pick up an item marked as prison property that is not theirs to take - repeated every tick they stand on it, so it is rate limited and does not go in chat. No <prefix>. Leave empty to disable.")
    private final String jailPropertyPickupBlockedMiniMessage;

    @ConfigValue(fieldName = "jail-property-deposit-blocked-minimessage", comment = "Sent to a prisoner who tried to put prison property into a container the outside can reach. Chat rather than the action bar: the container screen covers the hotbar, so they read it when they close it. Leave empty to disable.")
    private final String jailPropertyDepositBlockedMiniMessage;

    @ConfigValue(fieldName = "belongings-returned-minimessage", comment = "Sent to a freed prisoner when their belongings are handed back. Placeholders: %item_count%. Leave empty to disable.")
    private final String belongingsReturnedMiniMessage;

    @ConfigValue(fieldName = "belongings-forfeited-minimessage", comment = "Sent to a recaptured fugitive when what they were carrying at large is taken off them at the point of capture. It never joins what the property room already holds - see forfeit-belongings-on-recapture in jailing-config.yml for whether it is destroyed or dropped. Placeholders: %item_count%. Leave empty to disable.")
    private final String belongingsForfeitedMiniMessage;

    @ConfigValue(fieldName = "belongings-held-minimessage", comment = "Sent to a freed prisoner whose belongings could not be signed out of the property room, which normally means the database was unreachable. Nothing was lost - the property room still holds them and staff can hand them back. Leave empty to disable.")
    private final String belongingsHeldMiniMessage;

    @ConfigValue(fieldName = "processing-rights-minimessage", comment = "Read to a suspect the moment they are brought into a processing room in handcuffs and custody begins - the charge sheet and their rights. Placeholders: %reasons% (their outstanding charges), %officer_name%. Leave empty to disable.")
    private final String processingRightsMiniMessage;

    public JailNotificationConfig(
            @Nullable String releasedMiniMessage,
            @Nullable String exitBlockedMiniMessage,
            @Nullable String remainingOnJoinMiniMessage,
            @Nullable String exitBypassedMiniMessage,
            @Nullable String alreadyJailedMiniMessage,
            @Nullable String sentenceReducedMiniMessage,
            @Nullable String bailPaidMiniMessage,
            @Nullable String belongingsConfiscatedMiniMessage,
            @Nullable String jailPropertyPickupBlockedMiniMessage,
            @Nullable String jailPropertyDepositBlockedMiniMessage,
            @Nullable String belongingsReturnedMiniMessage,
            @Nullable String belongingsForfeitedMiniMessage,
            @Nullable String belongingsHeldMiniMessage,
            @Nullable String processingRightsMiniMessage
    ) {
        this.releasedMiniMessage = releasedMiniMessage;
        this.exitBlockedMiniMessage = exitBlockedMiniMessage;
        this.remainingOnJoinMiniMessage = remainingOnJoinMiniMessage;
        this.exitBypassedMiniMessage = exitBypassedMiniMessage;
        this.alreadyJailedMiniMessage = alreadyJailedMiniMessage;
        this.sentenceReducedMiniMessage = sentenceReducedMiniMessage;
        this.bailPaidMiniMessage = bailPaidMiniMessage;
        this.belongingsConfiscatedMiniMessage = belongingsConfiscatedMiniMessage;
        this.jailPropertyPickupBlockedMiniMessage = jailPropertyPickupBlockedMiniMessage;
        this.jailPropertyDepositBlockedMiniMessage = jailPropertyDepositBlockedMiniMessage;
        this.belongingsReturnedMiniMessage = belongingsReturnedMiniMessage;
        this.belongingsForfeitedMiniMessage = belongingsForfeitedMiniMessage;
        this.belongingsHeldMiniMessage = belongingsHeldMiniMessage;
        this.processingRightsMiniMessage = processingRightsMiniMessage;
    }

    public JailNotificationConfig(@NotNull GeneratedJailNotificationConfig generated) {
        this(
                generated.getReleasedMiniMessage(),
                generated.getExitBlockedMiniMessage(),
                generated.getRemainingOnJoinMiniMessage(),
                generated.getExitBypassedMiniMessage(),
                generated.getAlreadyJailedMiniMessage(),
                generated.getSentenceReducedMiniMessage(),
                generated.getBailPaidMiniMessage(),
                generated.getBelongingsConfiscatedMiniMessage(),
                generated.getJailPropertyPickupBlockedMiniMessage(),
                generated.getJailPropertyDepositBlockedMiniMessage(),
                generated.getBelongingsReturnedMiniMessage(),
                generated.getBelongingsForfeitedMiniMessage(),
                generated.getBelongingsHeldMiniMessage(),
                generated.getProcessingRightsMiniMessage()
        );
    }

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
