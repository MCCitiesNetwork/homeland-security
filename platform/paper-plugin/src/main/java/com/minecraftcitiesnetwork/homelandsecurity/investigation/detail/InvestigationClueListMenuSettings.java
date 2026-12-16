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
        @Setting("clue-item-button-minimessage") @Required @NotNull String clueItemButtonMiniMessage,
        @Setting("clue-reveal-item-minimessage") @Required @NotNull String clueRevealItemMiniMessage,
        @Setting("clue-reveal-corpse-minimessage") @Required @NotNull String clueRevealCorpseMiniMessage,
        @Setting("clue-reveal-unknown-minimessage") @Required @NotNull String clueRevealUnknownMiniMessage,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("no-clues-minimessage") @Required @NotNull String noCluesMiniMessage
) implements ScreenSettings {
}
