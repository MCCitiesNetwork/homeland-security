package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/void-detail-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidDetailMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("body-minimessage") String bodyMiniMessage,
        @Setting("charge-line-minimessage") String chargeLineMiniMessage,
        @Setting("no-charges-text-minimessage") String noChargesTextMiniMessage,
        @Setting("records-cleared-text-minimessage") String recordsClearedTextMiniMessage,
        @Setting("records-not-cleared-text-minimessage") String recordsNotClearedTextMiniMessage,
        @Setting("gone-text-minimessage") String goneTextMiniMessage,
        @Setting("no-players-text") String noPlayersText,
        @Setting("no-sentence-text") String noSentenceText,
        @Setting("no-reason-text") String noReasonText,
        @Setting("open-case-label") String openCaseLabel,
        @Setting("reinstate-label") String reinstateLabel,
        @Setting("clear-records-label") String clearRecordsLabel,
        @Setting("delete-label") String deleteLabel,
        @Setting("records-cleared-status") String recordsClearedStatus,
        @Setting("mark-upheld-label") String markUpheldLabel,
        @Setting("upheld-status") String upheldStatus,
        @Setting("upheld-text-minimessage") String upheldTextMiniMessage
) implements ScreenSettings {
}
