package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ReasonSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/void-case-confirm-menu.yml}, as
 * Configurate reads them. {@link VoidCaseConfirmMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidCaseConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("nothing-to-erase-text-minimessage") String nothingToEraseTextMiniMessage,
        @Setting("kept-jailing-line-minimessage") String keptJailingLineMiniMessage,
        @Setting("missing-reason-minimessage") String missingReasonMiniMessage,
        @Setting("reason-input-label-minimessage") String reasonInputLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("confirm-label") String confirmLabel,
        @Setting("voided-status-minimessage") String voidedStatusMiniMessage
) implements ReasonSettings {

    public VoidCaseConfirmMenuSettings {
        reasonInputMaxLength = ReasonSettings.maxLength(reasonInputMaxLength);
    }
}
