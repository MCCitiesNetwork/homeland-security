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

    @ConfigValue(fieldName = "sentence-reduced-minimessage", comment = "Sent to a prisoner when mining a jail-mine block reduces their sentence. Placeholders: %reduced_time%, %remaining_time%, %block%. Leave empty to disable.")
    private final String sentenceReducedMiniMessage;

    @ConfigValue(fieldName = "bail-paid-minimessage", comment = "Sent to a prisoner when somebody pays their bail and they walk free. Placeholders: %payer_name%, %amount%, %jail_name%. Leave empty to disable.")
    private final String bailPaidMiniMessage;

    public JailNotificationConfig(
            @Nullable String releasedMiniMessage,
            @Nullable String exitBlockedMiniMessage,
            @Nullable String remainingOnJoinMiniMessage,
            @Nullable String exitBypassedMiniMessage,
            @Nullable String alreadyJailedMiniMessage,
            @Nullable String sentenceReducedMiniMessage,
            @Nullable String bailPaidMiniMessage
    ) {
        this.releasedMiniMessage = releasedMiniMessage;
        this.exitBlockedMiniMessage = exitBlockedMiniMessage;
        this.remainingOnJoinMiniMessage = remainingOnJoinMiniMessage;
        this.exitBypassedMiniMessage = exitBypassedMiniMessage;
        this.alreadyJailedMiniMessage = alreadyJailedMiniMessage;
        this.sentenceReducedMiniMessage = sentenceReducedMiniMessage;
        this.bailPaidMiniMessage = bailPaidMiniMessage;
    }

    public JailNotificationConfig(@NotNull GeneratedJailNotificationConfig generated) {
        this(
                generated.getReleasedMiniMessage(),
                generated.getExitBlockedMiniMessage(),
                generated.getRemainingOnJoinMiniMessage(),
                generated.getExitBypassedMiniMessage(),
                generated.getAlreadyJailedMiniMessage(),
                generated.getSentenceReducedMiniMessage(),
                generated.getBailPaidMiniMessage()
        );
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
     * Message for a prisoner whose sentence was reduced by mining in the jail mine.
     *
     * @param placeholders placeholder map to resolve
     * @return the resolved message, or {@code null} if this notification is disabled
     */
    public @Nullable Component getSentenceReducedNotification(@NotNull Map<String, String> placeholders) {
        return parseOrNull(sentenceReducedMiniMessage, placeholders);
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
