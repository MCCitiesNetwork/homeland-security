package net.democracycraft.homelandSecurity.internal.data.config.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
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
@ConfigSerializable
public record PayoutNotificationConfig(
        @Setting("arrest-paid-minimessage") String arrestPaidMiniMessage,
        @Setting("solved-case-paid-minimessage") String solvedCasePaidMiniMessage,
        @Setting("not-paid-insufficient-funds-minimessage") String notPaidInsufficientFundsMiniMessage,
        @Setting("not-paid-no-government-minimessage") String notPaidNoGovernmentMiniMessage,
        @Setting("not-paid-refused-minimessage") String notPaidRefusedMiniMessage,
        @Setting("not-paid-unavailable-minimessage") String notPaidUnavailableMiniMessage
) {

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
