package com.minecraftcitiesnetwork.homelandsecurity.notification;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * What an officer or detective is told about being paid, and about not being.
 * <p>
 * A failure has its own line per reason, because they want different things of whoever reads them:
 * an empty treasury is worth chasing a mayor about, a missing region flag is worth telling staff,
 * and a refused transfer is worth neither. Blank any of them to keep that reason to the console.
 */
@ConfigSerializable
public record PayoutNotificationSettings(
        @Setting("arrest-paid-minimessage") @Required @NotNull String arrestPaidMiniMessage,
        @Setting("solved-case-paid-minimessage") @Required @NotNull String solvedCasePaidMiniMessage,
        @Setting("not-paid-insufficient-funds-minimessage") @Required @NotNull String notPaidInsufficientFundsMiniMessage,
        @Setting("not-paid-no-government-minimessage") @Required @NotNull String notPaidNoGovernmentMiniMessage,
        @Setting("not-paid-refused-minimessage") @Required @NotNull String notPaidRefusedMiniMessage,
        @Setting("not-paid-unavailable-minimessage") @Required @NotNull String notPaidUnavailableMiniMessage
) {

    /**
     * The line for a payout that went through.
     *
     * @param arrest       true for an arrest, false for a solved case
     * @param placeholders the resolved placeholders
     * @return the message, empty when that line is disabled
     */
    public @NotNull Optional<Component> getPaidNotification(boolean arrest, @NotNull Map<String, String> placeholders) {
        return parse(arrest ? arrestPaidMiniMessage : solvedCasePaidMiniMessage, placeholders);
    }

    /**
     * The line for a payout that did not.
     *
     * @param result       why it did not; {@code SUCCESS} and {@code NOTHING_OWED} have no line
     * @param placeholders the resolved placeholders
     * @return the message, empty when that reason is disabled or is not a failure
     */
    public @NotNull Optional<Component> getNotPaidNotification(
            @NotNull PayoutService.PayoutResult result,
            @NotNull Map<String, String> placeholders) {
        String template = switch (result) {
            case INSUFFICIENT_FUNDS -> notPaidInsufficientFundsMiniMessage;
            case NO_GOVERNMENT -> notPaidNoGovernmentMiniMessage;
            case REFUSED -> notPaidRefusedMiniMessage;
            case UNAVAILABLE -> notPaidUnavailableMiniMessage;
            // Nothing went wrong, so there is nothing to explain.
            case SUCCESS, NOTHING_OWED -> "";
        };

        return parse(template, placeholders);
    }

    private static @NotNull Optional<Component> parse(@NotNull String template, @NotNull Map<String, String> placeholders) {
        if (template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(template, placeholders));
    }
}
