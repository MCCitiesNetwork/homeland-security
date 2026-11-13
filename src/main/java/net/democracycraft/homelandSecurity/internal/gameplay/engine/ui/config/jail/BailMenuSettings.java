package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/bail-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record BailMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("prisoner-line-minimessage") String prisonerLineMiniMessage,
        @Setting("remaining-line-minimessage") String remainingLineMiniMessage,
        @Setting("amount-line-minimessage") String amountLineMiniMessage,
        @Setting("pay-button-label") String payButtonLabel,
        @Setting("not-jailed-minimessage") String notJailedMiniMessage,
        @Setting("bails-disabled-minimessage") String bailsDisabledMiniMessage,
        @Setting("paid-text") String paidText,
        @Setting("not-jailed-text") String notJailedText,
        @Setting("bails-disabled-text") String bailsDisabledText,
        @Setting("insufficient-funds-text") String insufficientFundsText,
        @Setting("payment-failed-text") String paymentFailedText,
        @Setting("payment-unavailable-text") String paymentUnavailableText
) implements ScreenSettings {
}
