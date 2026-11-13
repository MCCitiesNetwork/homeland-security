package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation-scanner-main-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record InvestigationScannerMainMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("carried-evidence-header-mini-message") String carriedEvidenceHeaderMiniMessage,
        @Setting("carried-evidence-line-mini-message") String carriedEvidenceLineMiniMessage,
        @Setting("carried-evidence-none-mini-message") String carriedEvidenceNoneMiniMessage,
        @Setting("analyse-label") String analyseLabel,
        @Setting("nothing-carried-status") String nothingCarriedStatus
) implements ScreenSettings {
}
