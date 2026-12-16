package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/reinstate-void-confirm-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ReinstateVoidConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-line") @Required @NotNull String infoLine,
        @Setting("charge-entry") @Required @NotNull String chargeEntry,
        @Setting("no-charges-text-minimessage") @Required @NotNull String noChargesTextMiniMessage,
        @Setting("case-note-text-minimessage") @Required @NotNull String caseNoteTextMiniMessage,
        @Setting("case-back-cold-text-minimessage") @Required @NotNull String caseBackColdTextMiniMessage,
        @Setting("case-back-as-text-minimessage") @Required @NotNull String caseBackAsTextMiniMessage,
        @Setting("kind-case-text") @Required @NotNull String kindCaseText,
        @Setting("kind-charge-text") @Required @NotNull String kindChargeText,
        @Setting("no-reason-text") @Required @NotNull String noReasonText,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("reinstated-result") @Required @NotNull String reinstatedResult
) implements ScreenSettings {
}
