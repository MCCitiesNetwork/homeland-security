package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * The colours {@link DialogStyle} holds, one per use. Each names its key in
 * {@code game-config/menu-config/dialog-style.yml} and the value the file ships with.
 */
public enum StyleColour {
    /** The area name in each title, such as HOME. */
    AREA("open-colour", "#00AAFF", DialogStyleSettings::openColour),
    SCREEN_BUTTON("screen-button-colour", "#FFFFFF", DialogStyleSettings::screenButtonColour),
    ACTION("action-button-colour", "#2EE6A6", DialogStyleSettings::actionColour),
    SETTING("setting-button-colour", "#FFE44D", DialogStyleSettings::settingColour),
    IRREVERSIBLE("irreversible-button-colour", "#FF2E2E", DialogStyleSettings::irreversibleColour),
    EXIT("exit-button-colour", "#FF4D4D", DialogStyleSettings::exitColour),
    PAGING("paging-button-colour", "#FFFFFF", DialogStyleSettings::pagingColour),
    /** The part of a button that says something waits on the player. */
    WAITING("waiting-colour", "#FFB000", DialogStyleSettings::waitingColour),
    LABEL("label-colour", "#9AA4BA", DialogStyleSettings::labelColour),
    VALUE("value-colour", "#EEF1F8", DialogStyleSettings::valueColour),
    KEY("key-colour", "#FFD98C", DialogStyleSettings::keyColour),
    SUCCESS("success-status-colour", "#44E06A", DialogStyleSettings::successColour),
    ERROR("error-status-colour", "#FF4D4D", DialogStyleSettings::errorColour);

    private final @NotNull String key;
    private final @NotNull String shipped;
    private final @NotNull Function<DialogStyleSettings, @Nullable String> setting;

    StyleColour(@NotNull String key, @NotNull String shipped,
                @NotNull Function<DialogStyleSettings, @Nullable String> setting) {
        this.key = key;
        this.shipped = shipped;
        this.setting = setting;
    }

    /** The key in {@code dialog-style.yml}. */
    public @NotNull String key() {
        return key;
    }

    /** The hex colour the file ships with, used in place of one that cannot be read. */
    public @NotNull String shipped() {
        return shipped;
    }

    /** The value {@code settings} holds for this colour, as written. */
    @Nullable String configured(@NotNull DialogStyleSettings settings) {
        return setting.apply(settings);
    }
}
