package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation-scanner-main-menu.yml}, as
 * Configurate reads them. {@link InvestigationScannerMainMenuConfig} is built from this and is what
 * the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationScannerMainMenuSettings(
        @Setting("title-width") int titleWidth,
        @Setting("description-width") int descriptionWidth,
        @Setting("title-mini-message") String title,
        @Setting("carried-evidence-header-mini-message") String carriedEvidenceHeaderMiniMessage,
        @Setting("carried-evidence-line-mini-message") String carriedEvidenceLineMiniMessage,
        @Setting("carried-evidence-none-mini-message") String carriedEvidenceNoneMiniMessage,
        @Setting("carried-evidence-width") int carriedEvidenceWidth,
        @Setting("analyse-button-mini-message") String analyseButtonMiniMessage,
        @Setting("analyse-button-width") int analyseButtonWidth,
        @Setting("close-button-mini-message") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth
) {
}
