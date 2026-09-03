package net.democracycraft.homelandSecurity.internal.data.config.notification;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What an officer or detective is told about being paid, and about not being.
 * <p>
 * A failure has its own line per reason, because they want different things of whoever reads them:
 * an empty treasury is worth chasing a mayor about, a missing region flag is worth telling staff,
 * and a refused transfer is worth neither. Blank any of them to keep that reason to the console.
 */
@Configurable(name = "GeneratedPayoutNotificationConfig")
public class PayoutNotificationConfig {

    @ConfigValue(fieldName = "arrest-paid-minimessage", comment = "Sent to the officer when an arrest is paid for. Placeholders: %amount% (formatted by the server's economy), %player% (who was arrested) and %wanted_level%. Leave empty to disable.")
    private final String arrestPaidMiniMessage;

    @ConfigValue(fieldName = "solved-case-paid-minimessage", comment = "Sent to each detective when a solved case is paid for. Placeholders: %amount%, %investigation_...%. Leave empty to disable.")
    private final String solvedCasePaidMiniMessage;

    @ConfigValue(fieldName = "not-paid-insufficient-funds-minimessage", comment = "Why a payout did not arrive: the paying government could not afford it. Placeholders: %amount% and %work% (what was done, phrased to sit inside a sentence: 'arresting Steve', 'solving Kaito Murder'). Leave empty to disable.")
    private final String notPaidInsufficientFundsMiniMessage;

    @ConfigValue(fieldName = "not-paid-no-government-minimessage", comment = "Sent when no government funds police work there, or the one named has no account. Placeholders: %amount%, %work%. Leave empty to disable.")
    private final String notPaidNoGovernmentMiniMessage;

    @ConfigValue(fieldName = "not-paid-refused-minimessage", comment = "Sent when the economy took the transfer and refused it. Placeholders: %amount%, %work%. Leave empty to disable.")
    private final String notPaidRefusedMiniMessage;

    @ConfigValue(fieldName = "not-paid-unavailable-minimessage", comment = "Sent when no economy is connected at all. Placeholders: %amount%, %work%. Off by default: a server with no economy is a fact about the server, not news after every arrest.")
    private final String notPaidUnavailableMiniMessage;

    public PayoutNotificationConfig(
            @Nullable String arrestPaidMiniMessage,
            @Nullable String solvedCasePaidMiniMessage,
            @Nullable String notPaidInsufficientFundsMiniMessage,
            @Nullable String notPaidNoGovernmentMiniMessage,
            @Nullable String notPaidRefusedMiniMessage,
            @Nullable String notPaidUnavailableMiniMessage
    ) {
        this.arrestPaidMiniMessage = arrestPaidMiniMessage;
        this.solvedCasePaidMiniMessage = solvedCasePaidMiniMessage;
        this.notPaidInsufficientFundsMiniMessage = notPaidInsufficientFundsMiniMessage;
        this.notPaidNoGovernmentMiniMessage = notPaidNoGovernmentMiniMessage;
        this.notPaidRefusedMiniMessage = notPaidRefusedMiniMessage;
        this.notPaidUnavailableMiniMessage = notPaidUnavailableMiniMessage;
    }

    public PayoutNotificationConfig(@NotNull GeneratedPayoutNotificationConfig generated) {
        this(
                generated.getArrestPaidMiniMessage(),
                generated.getSolvedCasePaidMiniMessage(),
                generated.getNotPaidInsufficientFundsMiniMessage(),
                generated.getNotPaidNoGovernmentMiniMessage(),
                generated.getNotPaidRefusedMiniMessage(),
                generated.getNotPaidUnavailableMiniMessage()
        );
    }

    /**
     * The line for a payout that went through.
     *
     * @param arrest       true for an arrest, false for a solved case
     * @param placeholders the resolved placeholders
     * @return the message, or null when that line is disabled
     */
    public @Nullable Component getPaidNotification(boolean arrest, @NotNull Map<String, String> placeholders) {
        return parseOrNull(arrest ? arrestPaidMiniMessage : solvedCasePaidMiniMessage, placeholders);
    }

    /**
     * The line for a payout that did not.
     *
     * @param result       why it did not; {@code SUCCESS} and {@code NOTHING_OWED} have no line
     * @param placeholders the resolved placeholders
     * @return the message, or null when that reason is disabled or is not a failure
     */
    public @Nullable Component getNotPaidNotification(
            @NotNull PayoutService.PayoutResult result,
            @NotNull Map<String, String> placeholders) {
        String template = switch (result) {
            case INSUFFICIENT_FUNDS -> notPaidInsufficientFundsMiniMessage;
            case NO_GOVERNMENT -> notPaidNoGovernmentMiniMessage;
            case REFUSED -> notPaidRefusedMiniMessage;
            case UNAVAILABLE -> notPaidUnavailableMiniMessage;
            // Nothing went wrong, so there is nothing to explain.
            case SUCCESS, NOTHING_OWED -> null;
        };

        return parseOrNull(template, placeholders);
    }

    private static @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> placeholders) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }
}
