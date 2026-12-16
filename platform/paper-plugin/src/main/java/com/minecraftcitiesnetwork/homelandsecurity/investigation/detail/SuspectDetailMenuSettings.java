package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/suspect-detail-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record SuspectDetailMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("suspect-detail-minimessage") @Required @NotNull String suspectDetailMiniMessage,
        @Setting("no-weapon-text") @Required @NotNull String noWeaponText,
        @Setting("unknown-world-text") @Required @NotNull String unknownWorldText
) implements ScreenSettings {
}
