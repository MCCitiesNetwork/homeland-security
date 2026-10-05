package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-create-menu.yml}, as Configurate
 * reads them. {@link WantedCreateMenuConfig} is built from this and is what the plugin uses; what
 * each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedCreateMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("info-text-width") int infoTextWidth,
        @Setting("input-width") int inputWidth,
        @Setting("reason-label-minimessage") String reasonLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("reason-input-lines") int reasonInputLines,
        @Setting("reason-input-height") int reasonInputHeight,
        @Setting("victim-label-minimessage") String victimLabelMiniMessage,
        @Setting("victim-input-max-length") int victimInputMaxLength,
        @Setting("sentence-amount-input-label-minimessage") String sentenceAmountInputLabelMiniMessage,
        @Setting("sentence-amount-initial") int sentenceAmountInitial,
        @Setting("sentence-amount-max") int sentenceAmountMax,
        @Setting("sentence-unit-input-label-minimessage") String sentenceUnitInputLabelMiniMessage,
        @Setting("sentence-unit-minutes-label-minimessage") String sentenceUnitMinutesLabelMiniMessage,
        @Setting("sentence-unit-hours-label-minimessage") String sentenceUnitHoursLabelMiniMessage,
        @Setting("sentence-unit-days-label-minimessage") String sentenceUnitDaysLabelMiniMessage,
        @Setting("fine-amount-input-label-minimessage") String fineAmountInputLabelMiniMessage,
        @Setting("fine-amount-initial") int fineAmountInitial,
        @Setting("fine-amount-max") int fineAmountMax,
        @Setting("fine-amount-step") int fineAmountStep,
        @Setting("confirm-button-minimessage") String confirmButtonMiniMessage,
        @Setting("confirm-button-width") int confirmButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("created-with-fine-minimessage") String createdMiniMessage,
        @Setting("unknown-victim-minimessage") String unknownVictimMiniMessage,
        @Setting("missing-reason-minimessage") String missingReasonMiniMessage
) {
}
