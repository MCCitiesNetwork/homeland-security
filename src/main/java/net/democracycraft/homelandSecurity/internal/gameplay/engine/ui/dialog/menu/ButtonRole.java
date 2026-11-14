package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What a button does. The role sets the label's colour, never the label itself.
 */
public enum ButtonRole {

    /** Opens another screen. */
    OPEN(StyleColour.SCREEN_BUTTON, false),
    /** The screen's main action. */
    ACTION(StyleColour.ACTION, true),
    /** Changes a setting. */
    SETTING(StyleColour.SETTING, false),
    /** An action that cannot be undone. */
    IRREVERSIBLE(StyleColour.IRREVERSIBLE, true),
    /** Back, Cancel or Close, in the exit slot. */
    EXIT(StyleColour.EXIT, true),
    /** The previous or next page of a list. */
    PAGING(StyleColour.PAGING, false),
    /** A list row. Its label is already coloured part by part. */
    ROW(null, false);

    private final @Nullable StyleColour colour;
    private final boolean bold;

    ButtonRole(@Nullable StyleColour colour, boolean bold) {
        this.colour = colour;
        this.bold = bold;
    }

    /**
     * The label as the button shows it: the role's colour, and bold for ACTION, IRREVERSIBLE and EXIT. A ROW label is returned as it is.
     */
    public @NotNull Component render(@NotNull Component label, @NotNull DialogStyle style) {
        if (colour == null) {
            return label;
        }
        return label.color(style.colour(colour)).decoration(TextDecoration.BOLD, bold);
    }
}
