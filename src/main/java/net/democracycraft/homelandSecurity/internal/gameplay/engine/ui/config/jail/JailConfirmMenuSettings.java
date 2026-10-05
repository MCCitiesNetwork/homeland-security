package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-confirm-menu.yml}, as Configurate reads
 * them. {@link JailConfirmMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record JailConfirmMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("send-to-jail-button-minimessage") String sendToJailButtonMiniMessage,
        @Setting("send-to-jail-button-width") int sendToJailButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("info-text-width") int infoTextWidth,
        @Setting("fugitive-return-minimessage") String fugitiveReturnMiniMessage,
        @Setting("jailing-reason-input-max-length") int jailingReasonInputMaxLength,
        @Setting("jailing-reason-input-max-lines") int jailingReasonInputMaxLines,
        @Setting("jailing-reason-input-max-height") int jailingReasonInputMaxHeight,
        @Setting("jailing-reason-input-width") int jailingReasonInputWidth,
        @Setting("jailing-reason-input-label-minimessage") String jailingReasonInputLabelMiniMessage,
        @Setting("time-amount-input-label-minimessage") String timeAmountInputLabelMiniMessage,
        @Setting("time-amount-input-width") int timeAmountInputWidth,
        @Setting("time-amount-input-max-length") int timeAmountInputMaxLength,
        @Setting("time-amount-max") int timeAmountMax,
        @Setting("time-unit-input-label-minimessage") String timeUnitInputLabelMiniMessage,
        @Setting("time-unit-input-width") int timeUnitInputWidth,
        @Setting("time-unit-seconds-label-minimessage") String timeUnitSecondsLabelMiniMessage,
        @Setting("time-unit-minutes-label-minimessage") String timeUnitMinutesLabelMiniMessage,
        @Setting("time-unit-hours-label-minimessage") String timeUnitHoursLabelMiniMessage,
        @Setting("time-unit-days-label-minimessage") String timeUnitDaysLabelMiniMessage,
        @Setting("auto-reason") String autoReason,
        @Setting("wanted-reasons-separator") String wantedReasonsSeparator,
        @Setting("wanted-reasons-empty") String wantedReasonsEmpty,
        @Setting("minutes-per-wanted-point") int minutesPerWantedPoint
) {
}
