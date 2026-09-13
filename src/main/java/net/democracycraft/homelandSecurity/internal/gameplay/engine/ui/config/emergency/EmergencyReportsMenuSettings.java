package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/emergency-reports-menu.yml}, as
 * Configurate reads them. {@link EmergencyReportsMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record EmergencyReportsMenuSettings(
        @Setting("menu-title") String menuTitle,
        @Setting("body-text") String bodyText,
        @Setting("no-reports-text") String noReportsText,
        @Setting("close-button") String closeButton,
        @Setting("close-button-width") int closeButtonWidth,
        @Setting("max-tracking-minutes") int maxTrackingMinutes,
        @Setting("max-open-investigations-per-detective") int maxOpenInvestigationsPerDetective,
        @Setting("auto-close-enabled") boolean autoCloseEnabled,
        @Setting("auto-close-age-minutes") int autoCloseAgeMinutes,
        @Setting("investigation-tooltip") String investigationTooltip,
        @Setting("investigation-buttons-width") int buttonsWidth
) {
}
