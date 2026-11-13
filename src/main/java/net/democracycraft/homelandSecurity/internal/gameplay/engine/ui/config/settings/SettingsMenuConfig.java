package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.settings;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings.PersonalSetting;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The Settings screen's text, with its placeholders bound.
 * <p>
 * Placeholders: {@code %player_name%}.
 */
public class SettingsMenuConfig extends ScreenText<SettingsMenuSettings> {

    public SettingsMenuConfig(@NotNull SettingsMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The checkbox label for one setting. */
    public @NotNull Component label(@NotNull PersonalSetting setting) {
        SettingsMenuSettings settings = settings();
        return text(switch (setting) {
            case STEP_ACTION_BAR -> settings.stepActionBarLabel();
            case CONSENT -> settings.consentLabel();
            case PERFORMANCE_MODE -> settings.performanceModeLabel();
        });
    }

    /** The part of the status line naming one setting's new value. */
    public @NotNull Component changedStatus(@NotNull PersonalSetting setting, boolean on) {
        SettingsMenuSettings settings = settings();
        return text(switch (setting) {
            case STEP_ACTION_BAR -> on ? settings.stepActionBarOnStatus() : settings.stepActionBarOffStatus();
            case CONSENT -> on ? settings.consentOnStatus() : settings.consentOffStatus();
            case PERFORMANCE_MODE -> on ? settings.performanceModeOnStatus() : settings.performanceModeOffStatus();
        });
    }
}
