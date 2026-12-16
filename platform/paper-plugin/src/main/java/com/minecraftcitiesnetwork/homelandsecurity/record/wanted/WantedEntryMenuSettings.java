package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-entry-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedEntryMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("entry-detail-case-minimessage") @Required @NotNull String entryDetailCaseMiniMessage,
        @Setting("entry-detail-no-case-minimessage") @Required @NotNull String entryDetailNoCaseMiniMessage,
        @Setting("audit-label") @Required @NotNull String auditLabel,
        @Setting("void-label") @Required @NotNull String voidLabel,
        @Setting("delete-label") @Required @NotNull String deleteLabel,
        @Setting("unknown-case-text") @Required @NotNull String unknownCaseText,
        @Setting("none-text") @Required @NotNull String noneText,
        @Setting("victim-note-text") @Required @NotNull String victimNoteText,
        @Setting("no-reason-text") @Required @NotNull String noReasonText,
        @Setting("status-outstanding-minimessage") @Required @NotNull String statusOutstandingMiniMessage,
        @Setting("status-served-minimessage") @Required @NotNull String statusServedMiniMessage,
        @Setting("status-removed-minimessage") @Required @NotNull String statusRemovedMiniMessage,
        @Setting("status-cleared-minimessage") @Required @NotNull String statusClearedMiniMessage
) implements ScreenSettings {
}
