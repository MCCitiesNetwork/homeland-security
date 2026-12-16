package com.minecraftcitiesnetwork.homelandsecurity.home;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/home-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record HomeMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("back-subject") @Required @NotNull String backSubject,
        @Setting("summary-minimessage") @Required @NotNull String summaryMiniMessage,
        @Setting("my-status-label") @Required @NotNull String myStatusLabel,
        @Setting("my-debts-label") @Required @NotNull String myDebtsLabel,
        @Setting("case-board-button-label") @Required @NotNull String caseBoardButtonLabel,
        @Setting("case-board-waiting-text") @Required @NotNull String caseBoardWaitingText,
        @Setting("emergency-calls-button-label") @Required @NotNull String emergencyCallsButtonLabel,
        @Setting("most-wanted-label") @Required @NotNull String mostWantedLabel,
        @Setting("look-up-label") @Required @NotNull String lookUpLabel,
        @Setting("outstanding-debts-label") @Required @NotNull String outstandingDebtsLabel,
        @Setting("voided-button-label") @Required @NotNull String voidedButtonLabel,
        @Setting("voided-waiting-text") @Required @NotNull String voidedWaitingText,
        @Setting("duel-label") @Required @NotNull String duelLabel,
        @Setting("settings-label") @Required @NotNull String settingsLabel,
        @Setting("admin-label") @Required @NotNull String adminLabel,
        @Setting("my-status-tooltip") @Required @NotNull String myStatusTooltip,
        @Setting("my-debts-tooltip") @Required @NotNull String myDebtsTooltip,
        @Setting("case-board-tooltip") @Required @NotNull String caseBoardTooltip,
        @Setting("emergency-calls-tooltip") @Required @NotNull String emergencyCallsTooltip,
        @Setting("most-wanted-tooltip") @Required @NotNull String mostWantedTooltip,
        @Setting("look-up-tooltip") @Required @NotNull String lookUpTooltip,
        @Setting("outstanding-debts-tooltip") @Required @NotNull String outstandingDebtsTooltip,
        @Setting("voided-tooltip") @Required @NotNull String voidedTooltip,
        @Setting("duel-tooltip") @Required @NotNull String duelTooltip,
        @Setting("settings-tooltip") @Required @NotNull String settingsTooltip,
        @Setting("admin-tooltip") @Required @NotNull String adminTooltip
) implements ScreenSettings {
}
