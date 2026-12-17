package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-clue-list-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record InvestigationClueListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("investigation-name-minimessage") @Required @NotNull String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") @Required @NotNull String investigationStatusMiniMessage,
        @Setting("clue-entry") @Required @NotNull String clueEntry,
        @Setting("clue-item-owner-entry") @Required @NotNull String clueItemOwnerEntry,
        @Setting("clue-corpse-owner-entry") @Required @NotNull String clueCorpseOwnerEntry,
        @Setting("clue-unknown-owner-entry") @Required @NotNull String clueUnknownOwnerEntry,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("no-clues-minimessage") @Required @NotNull String noCluesMiniMessage
) implements ScreenSettings {
}
