package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The result of an action, shown as the first line of the screen the player lands on.
 *
 * @param success whether the action succeeded
 * @param text    what happened
 */
public record StatusLine(boolean success, @NotNull Component text) {

    private static final String SUCCESS_MARK = "✔ ";
    private static final String ERROR_MARK = "✘ ";

    /** A line for an action that succeeded. */
    public static @NotNull StatusLine ok(@NotNull Component text) {
        return new StatusLine(true, text);
    }

    /** A line for an action that failed. */
    public static @NotNull StatusLine error(@NotNull Component text) {
        return new StatusLine(false, text);
    }

    /** A tick or a cross and the text, in the success or error colour. */
    public @NotNull Component component(@NotNull DialogStyle style) {
        StyleColour colour = success ? StyleColour.SUCCESS : StyleColour.ERROR;
        return Component.text(success ? SUCCESS_MARK : ERROR_MARK, style.colour(colour)).append(text);
    }

    /** The line as a dialog body, at the style's body width. */
    public @NotNull DialogBody body(@NotNull DialogStyle style) {
        return DialogBody.plainMessage(component(style), style.bodyWidth());
    }
}
