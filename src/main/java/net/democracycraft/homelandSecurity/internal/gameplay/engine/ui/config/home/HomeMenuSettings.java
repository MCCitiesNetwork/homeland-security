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
        @Setting("case-board-label") String caseBoardLabel,
        @Setting("emergency-calls-label") String emergencyCallsLabel,
        @Setting("most-wanted-label") String mostWantedLabel,
        @Setting("look-up-label") String lookUpLabel,
        @Setting("outstanding-debts-label") String outstandingDebtsLabel,
        @Setting("voided-label") String voidedLabel,
        @Setting("duel-label") String duelLabel,
        @Setting("settings-label") String settingsLabel,
        @Setting("admin-label") String adminLabel
) implements ScreenSettings {
}
