package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation-scanner-main-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record InvestigationScannerMainMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("carried-evidence-header-line") @Required @NotNull String carriedEvidenceHeaderLine,
        @Setting("carried-evidence-line-mini-message") @Required @NotNull String carriedEvidenceLineMiniMessage,
        @Setting("carried-evidence-none-mini-message") @Required @NotNull String carriedEvidenceNoneMiniMessage,
        @Setting("analyse-label") @Required @NotNull String analyseLabel,
        @Setting("nothing-carried-status") @Required @NotNull String nothingCarriedStatus
) implements ScreenSettings {
}
