package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-corpse-clue-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record InvestigationCorpseClueMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("clue-type") @Required @NotNull String clueType,
        @Setting("clue-name-minimessage") @Required @NotNull String clueNameMiniMessage,
        @Setting("clue-description-minimessage") @Required @NotNull String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") @Required @NotNull String ownerInfoMiniMessage,
        @Setting("corpse-head-display-height") int corpseHeadDisplayHeight,
        @Setting("corpse-head-display-width") int corpseHeadDisplayWidth
) implements ScreenSettings {
}
