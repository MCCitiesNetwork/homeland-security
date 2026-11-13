package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/audit-entry-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AuditEntryMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("jail-title-subject") String jailTitleSubject,
        @Setting("mode-investigation-label") String modeInvestigationLabel,
        @Setting("mode-attack-label") String modeAttackLabel,
        @Setting("mode-custom-label") String modeCustomLabel,
        @Setting("investigation-row-minimessage") String investigationRowMiniMessage,
        @Setting("attack-row-minimessage") String attackRowMiniMessage,
        @Setting("custom-row-minimessage") String customRowMiniMessage,
        @Setting("no-reason-text") String noReasonText,
        @Setting("no-results-minimessage") String noResultsMiniMessage,
        @Setting("empty-notice-minimessage") String emptyNoticeMiniMessage
) implements ScreenSettings {
}
