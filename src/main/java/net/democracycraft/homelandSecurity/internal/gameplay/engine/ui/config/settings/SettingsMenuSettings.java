package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.settings;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/settings-menu.yml}, as Configurate reads them.
 * {@link SettingsMenuConfig} is the screen's text, read from this; what each setting does is written
 * above it in the file.
 */
@ConfigSerializable
public record SettingsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("back-subject") String backSubject,
        @Setting("step-action-bar-label") String stepActionBarLabel,
        @Setting("consent-label") String consentLabel,
        @Setting("performance-mode-label") String performanceModeLabel,
        @Setting("save-label") String saveLabel,
        @Setting("step-action-bar-on-status") String stepActionBarOnStatus,
        @Setting("step-action-bar-off-status") String stepActionBarOffStatus,
        @Setting("consent-on-status") String consentOnStatus,
        @Setting("consent-off-status") String consentOffStatus,
        @Setting("performance-mode-on-status") String performanceModeOnStatus,
        @Setting("performance-mode-off-status") String performanceModeOffStatus,
        @Setting("nothing-changed-status") String nothingChangedStatus,
        @Setting("consent-in-combat-status") String consentInCombatStatus
) implements ScreenSettings {
}
