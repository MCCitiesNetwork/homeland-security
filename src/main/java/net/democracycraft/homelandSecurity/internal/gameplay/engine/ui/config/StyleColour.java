package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * The colours {@link DialogStyle} holds, one per use. Each names its key in
 * {@code game-config/menu-config/dialog-style.yml} and the value the file ships with.
 */
public enum StyleColour {
    OPEN("open-colour", "#00AAFF", DialogStyleSettings::openColour),
    ACTION("action-colour", "#7BE3D2", DialogStyleSettings::actionColour),
    SETTING("setting-colour", "#F4B862", DialogStyleSettings::settingColour),
    IRREVERSIBLE("irreversible-colour", "#FF8080", DialogStyleSettings::irreversibleColour),
    EXIT("exit-colour", "#9AA4BA", DialogStyleSettings::exitColour),
    PAGING("paging-colour", "#66CCFF", DialogStyleSettings::pagingColour),
    LABEL("label-colour", "#9AA4BA", DialogStyleSettings::labelColour),
    VALUE("value-colour", "#EEF1F8", DialogStyleSettings::valueColour),
    KEY("key-colour", "#FFD98C", DialogStyleSettings::keyColour),
    SUCCESS("success-colour", "#84DCA3", DialogStyleSettings::successColour),
    ERROR("error-colour", "#FF8080", DialogStyleSettings::errorColour);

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
