package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-file-cases-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerFileCasesMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("none-minimessage") String noneMiniMessage,
        @Setting("no-matches-minimessage") String noMatchesMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("suspect-text") String suspectText,
        @Setting("victim-text") String victimText,
        @Setting("detective-text") String detectiveText,
        @Setting("roles-separator") String rolesSeparator,
        @Setting("find-input-label") String findInputLabel,
        @Setting("role-input-label") String roleInputLabel,
        @Setting("role-all-label") String roleAllLabel,
        @Setting("role-suspect-label") String roleSuspectLabel,
        @Setting("role-victim-label") String roleVictimLabel,
        @Setting("role-detective-label") String roleDetectiveLabel
) implements ScreenSettings {
}
