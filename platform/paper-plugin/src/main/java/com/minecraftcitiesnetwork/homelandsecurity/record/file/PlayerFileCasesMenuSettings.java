package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-file-cases-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerFileCasesMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("count-line") @Required @NotNull String countLine,
        @Setting("none-minimessage") @Required @NotNull String noneMiniMessage,
        @Setting("no-matches-minimessage") @Required @NotNull String noMatchesMiniMessage,
        @Setting("row-minimessage") @Required @NotNull String rowMiniMessage,
        @Setting("suspect-text") @Required @NotNull String suspectText,
        @Setting("victim-text") @Required @NotNull String victimText,
        @Setting("detective-text") @Required @NotNull String detectiveText,
        @Setting("roles-separator") @Required @NotNull String rolesSeparator,
        @Setting("find-input-label") @Required @NotNull String findInputLabel,
        @Setting("role-input-label") @Required @NotNull String roleInputLabel,
        @Setting("role-all-label") @Required @NotNull String roleAllLabel,
        @Setting("role-suspect-label") @Required @NotNull String roleSuspectLabel,
        @Setting("role-victim-label") @Required @NotNull String roleVictimLabel,
        @Setting("role-detective-label") @Required @NotNull String roleDetectiveLabel
) implements ScreenSettings {
}
