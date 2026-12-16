package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/bail-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record BailMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("prisoner-line-minimessage") @Required @NotNull String prisonerLineMiniMessage,
        @Setting("remaining-line-minimessage") @Required @NotNull String remainingLineMiniMessage,
        @Setting("amount-line-minimessage") @Required @NotNull String amountLineMiniMessage,
        @Setting("pay-button-label") @Required @NotNull String payButtonLabel,
        @Setting("not-jailed-minimessage") @Required @NotNull String notJailedMiniMessage,
        @Setting("bails-disabled-minimessage") @Required @NotNull String bailsDisabledMiniMessage,
        @Setting("paid-text") @Required @NotNull String paidText,
        @Setting("not-jailed-text") @Required @NotNull String notJailedText,
        @Setting("bails-disabled-text") @Required @NotNull String bailsDisabledText,
        @Setting("insufficient-funds-text") @Required @NotNull String insufficientFundsText,
        @Setting("payment-failed-text") @Required @NotNull String paymentFailedText,
        @Setting("payment-unavailable-text") @Required @NotNull String paymentUnavailableText
) implements ScreenSettings {
}
