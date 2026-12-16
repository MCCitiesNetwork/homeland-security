package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/void-charge-confirm-menu.yml}, as
 * Configurate reads them. {@link VoidChargeConfirmMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidChargeConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-text-minimessage") @Required @NotNull String infoTextMiniMessage,
        @Setting("effect-record-line") @Required @NotNull String effectRecordLine,
        @Setting("effect-level-line") @Required @NotNull String effectLevelLine,
        @Setting("effect-jailing-line") @Required @NotNull String effectJailingLine,
        @Setting("effect-kept-entry") @Required @NotNull String effectKeptEntry,
        @Setting("effect-released-line") @Required @NotNull String effectReleasedLine,
        @Setting("effect-fine-line") @Required @NotNull String effectFineLine,
        @Setting("reason-input-label-minimessage") @Required @NotNull String reasonInputLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("missing-reason-minimessage") @Required @NotNull String missingReasonMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("voided-status") @Required @NotNull String voidedStatus
) implements ReasonSettings {

    public VoidChargeConfirmMenuSettings {
        reasonInputMaxLength = ReasonSettings.maxLength(reasonInputMaxLength);
    }
}
