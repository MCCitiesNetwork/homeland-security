package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/void-charge-confirm-menu.yml}, as
 * Configurate reads them. {@link VoidChargeConfirmMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidChargeConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("effect-record-line") String effectRecordLine,
        @Setting("effect-points-line") String effectPointsLine,
        @Setting("effect-jailing-line") String effectJailingLine,
        @Setting("effect-kept-line") String effectKeptLine,
        @Setting("effect-released-line") String effectReleasedLine,
        @Setting("effect-fine-line") String effectFineLine,
        @Setting("reason-input-label-minimessage") String reasonInputLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("missing-reason-minimessage") String missingReasonMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("voided-status") String voidedStatus
) implements ReasonSettings {

    public VoidChargeConfirmMenuSettings {
        reasonInputMaxLength = ReasonSettings.maxLength(reasonInputMaxLength);
    }
}
