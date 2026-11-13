package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.settings;

import org.jetbrains.annotations.NotNull;

/**
 * A setting a player changes for themselves on the Settings screen, in the order it lists them.
 * Each is the same switch as its command.
 */
public enum PersonalSetting {

    /** {@code /hs steps on|off}. */
    STEP_ACTION_BAR("step_action_bar"),
    /** {@code /hs consent on|off}. */
    CONSENT("consent"),
    /** {@code /hs performance on|off}. */
    PERFORMANCE_MODE("performance_mode");

    private final @NotNull String inputKey;

    PersonalSetting(@NotNull String inputKey) {
        this.inputKey = inputKey;
    }

    /** The key of the setting's checkbox in the dialog. */
    public @NotNull String inputKey() {
        return inputKey;
    }
}
