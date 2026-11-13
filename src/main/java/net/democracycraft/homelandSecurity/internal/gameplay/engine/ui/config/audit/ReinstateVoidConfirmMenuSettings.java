package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/reinstate-void-confirm-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ReinstateVoidConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("charge-line-minimessage") String chargeLineMiniMessage,
        @Setting("no-charges-text-minimessage") String noChargesTextMiniMessage,
        @Setting("case-note-text-minimessage") String caseNoteTextMiniMessage,
        @Setting("kind-case-text") String kindCaseText,
        @Setting("kind-charge-text") String kindChargeText,
        @Setting("no-reason-text") String noReasonText,
        @Setting("confirm-label") String confirmLabel,
        @Setting("reinstated-status") String reinstatedStatus
) implements ScreenSettings {
}
