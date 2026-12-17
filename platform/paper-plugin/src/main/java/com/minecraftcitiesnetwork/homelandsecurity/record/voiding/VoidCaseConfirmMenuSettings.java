package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ReasonSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/void-case-confirm-menu.yml}, as
 * Configurate reads them. {@link VoidCaseConfirmMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidCaseConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("question-line") @Required @NotNull String questionLine,
        @Setting("nothing-to-erase-line") @Required @NotNull String nothingToEraseLine,
        @Setting("kept-sentence-entry") @Required @NotNull String keptSentenceEntry,
        @Setting("missing-reason-minimessage") @Required @NotNull String missingReasonMiniMessage,
        @Setting("reason-input-label-minimessage") @Required @NotNull String reasonInputLabelMiniMessage,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("case-voided-result") @Required @NotNull String caseVoidedResult
) implements ReasonSettings {

    public VoidCaseConfirmMenuSettings {
        reasonInputMaxLength = ReasonSettings.maxLength(reasonInputMaxLength);
    }
}
