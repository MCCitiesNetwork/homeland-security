package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/admin-tools-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AdminToolsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("scanners-label") @Required @NotNull String scannersLabel,
        @Setting("minigames-label") @Required @NotNull String minigamesLabel,
        @Setting("shots-label") @Required @NotNull String shotsLabel,
        @Setting("reload-label") @Required @NotNull String reloadLabel,
        @Setting("reloaded-result") @Required @NotNull String reloadedResult,
        @Setting("reloaded-without-tools-status") @Required @NotNull String reloadedWithoutToolsStatus
) implements ScreenSettings {
}
