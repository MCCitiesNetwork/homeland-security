package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/scanner-list-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ScannerListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("info-line") @Required @NotNull String infoLine,
        @Setting("empty-minimessage") @Required @NotNull String emptyMiniMessage,
        @Setting("row-label") @Required @NotNull String rowLabel,
        @Setting("add-label") @Required @NotNull String addLabel,
        @Setting("look-at-block-result") @Required @NotNull String lookAtBlockResult,
        @Setting("already-there-status") @Required @NotNull String alreadyThereStatus,
        @Setting("added-status") @Required @NotNull String addedStatus
) implements ScreenSettings {
}
