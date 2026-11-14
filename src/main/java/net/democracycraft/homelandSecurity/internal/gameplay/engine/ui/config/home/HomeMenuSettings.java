package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.home;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/home-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record HomeMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("back-subject") String backSubject,
        @Setting("summary-minimessage") String summaryMiniMessage,
        @Setting("my-status-label") String myStatusLabel,
        @Setting("my-debts-label") String myDebtsLabel,
        @Setting("case-board-button-label") String caseBoardButtonLabel,
        @Setting("case-board-waiting-text") String caseBoardWaitingText,
        @Setting("emergency-calls-button-label") String emergencyCallsButtonLabel,
        @Setting("most-wanted-label") String mostWantedLabel,
        @Setting("look-up-label") String lookUpLabel,
        @Setting("outstanding-debts-label") String outstandingDebtsLabel,
        @Setting("voided-button-label") String voidedButtonLabel,
        @Setting("voided-waiting-text") String voidedWaitingText,
        @Setting("duel-label") String duelLabel,
        @Setting("settings-label") String settingsLabel,
        @Setting("admin-label") String adminLabel,
        @Setting("my-status-tooltip") String myStatusTooltip,
        @Setting("my-debts-tooltip") String myDebtsTooltip,
        @Setting("case-board-tooltip") String caseBoardTooltip,
        @Setting("emergency-calls-tooltip") String emergencyCallsTooltip,
        @Setting("most-wanted-tooltip") String mostWantedTooltip,
        @Setting("look-up-tooltip") String lookUpTooltip,
        @Setting("outstanding-debts-tooltip") String outstandingDebtsTooltip,
        @Setting("voided-tooltip") String voidedTooltip,
        @Setting("duel-tooltip") String duelTooltip,
        @Setting("settings-tooltip") String settingsTooltip,
        @Setting("admin-tooltip") String adminTooltip
) implements ScreenSettings {
}
