package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/bail-menu.yml}, as Configurate reads them.
 * {@link BailMenuConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record BailMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("prisoner-line-minimessage") String prisonerLineMiniMessage,
        @Setting("remaining-line-minimessage") String remainingLineMiniMessage,
        @Setting("amount-line-minimessage") String amountLineMiniMessage,
        @Setting("body-width") int bodyWidth,
        @Setting("pay-button-minimessage") String payButtonMiniMessage,
        @Setting("pay-button-width") int payButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("not-jailed-minimessage") String notJailedMiniMessage,
        @Setting("bails-disabled-minimessage") String bailsDisabledMiniMessage,
        @Setting("payment-success-minimessage") String paymentSuccessMiniMessage,
        @Setting("insufficient-funds-minimessage") String insufficientFundsMiniMessage,
        @Setting("payment-failed-minimessage") String paymentFailedMiniMessage,
        @Setting("payment-unavailable-minimessage") String paymentUnavailableMiniMessage
) {
}
