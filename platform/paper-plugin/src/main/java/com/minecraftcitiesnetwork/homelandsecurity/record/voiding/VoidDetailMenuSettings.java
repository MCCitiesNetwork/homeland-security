package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/void-detail-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidDetailMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("body-line") @Required @NotNull String bodyLine,
        @Setting("charge-entry") @Required @NotNull String chargeEntry,
        @Setting("no-charges-text-minimessage") @Required @NotNull String noChargesTextMiniMessage,
        @Setting("records-cleared-text-minimessage") @Required @NotNull String recordsClearedTextMiniMessage,
        @Setting("records-not-cleared-text-minimessage") @Required @NotNull String recordsNotClearedTextMiniMessage,
        @Setting("gone-text-minimessage") @Required @NotNull String goneTextMiniMessage,
        @Setting("no-players-text") @Required @NotNull String noPlayersText,
        @Setting("no-sentence-text") @Required @NotNull String noSentenceText,
        @Setting("no-reason-text") @Required @NotNull String noReasonText,
        @Setting("open-case-label") @Required @NotNull String openCaseLabel,
        @Setting("reinstate-label") @Required @NotNull String reinstateLabel,
        @Setting("clear-records-label") @Required @NotNull String clearRecordsLabel,
        @Setting("delete-label") @Required @NotNull String deleteLabel,
        @Setting("records-cleared-result") @Required @NotNull String recordsClearedResult,
        @Setting("mark-upheld-label") @Required @NotNull String markUpheldLabel,
        @Setting("upheld-status") @Required @NotNull String upheldStatus,
        @Setting("upheld-text-minimessage") @Required @NotNull String upheldTextMiniMessage
) implements ScreenSettings {
}
