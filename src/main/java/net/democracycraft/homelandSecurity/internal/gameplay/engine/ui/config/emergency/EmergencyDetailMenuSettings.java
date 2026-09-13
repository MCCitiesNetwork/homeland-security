package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/emergency-detail-menu-config.yml},
 * as Configurate reads them. {@link EmergencyDetailMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record EmergencyDetailMenuSettings(
        @Setting("title") String title,
        @Setting("description") String description,
        @Setting("description-width") int descriptionWidth,
        @Setting("back-button") String backButton,
        @Setting("back-button-tooltip") String backButtonToolTip,
        @Setting("back-width") int backWidth,
        @Setting("select-investigation-button") String selectInvestigationButton,
        @Setting("select-investigation-button-tooltip") String selectInvestigationButtonToolTip,
        @Setting("select-investigation-button-width") int selectInvestigationButtonWidth
) {
}
