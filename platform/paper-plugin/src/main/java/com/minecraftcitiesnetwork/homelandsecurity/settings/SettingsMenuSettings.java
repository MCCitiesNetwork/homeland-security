package com.minecraftcitiesnetwork.homelandsecurity.settings;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/settings-menu.yml}, as Configurate reads them.
 * {@link SettingsMenuConfig} is the screen's text, read from this; what each setting does is written
 * above it in the file.
 */
@ConfigSerializable
public record SettingsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("back-subject") @Required @NotNull String backSubject,
        @Setting("step-action-bar-label") @Required @NotNull String stepActionBarLabel,
        @Setting("consent-label") @Required @NotNull String consentLabel,
        @Setting("performance-mode-label") @Required @NotNull String performanceModeLabel,
        @Setting("save-label") @Required @NotNull String saveLabel,
        @Setting("step-action-bar-on-status") @Required @NotNull String stepActionBarOnStatus,
        @Setting("step-action-bar-off-status") @Required @NotNull String stepActionBarOffStatus,
        @Setting("consent-on-status") @Required @NotNull String consentOnStatus,
        @Setting("consent-off-status") @Required @NotNull String consentOffStatus,
        @Setting("performance-mode-on-status") @Required @NotNull String performanceModeOnStatus,
        @Setting("performance-mode-off-status") @Required @NotNull String performanceModeOffStatus,
        @Setting("nothing-changed-status") @Required @NotNull String nothingChangedStatus,
        @Setting("consent-in-combat-status") @Required @NotNull String consentInCombatStatus
) implements ScreenSettings {
}
