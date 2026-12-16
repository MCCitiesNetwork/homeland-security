package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.StyleColour;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * The result of an action, shown as the first line of the screen the player lands on, or
 * {@link #none()}: no line at all, which a screen shows nothing for.
 *
 * @param kind whether the action succeeded or failed, or that there is no line
 * @param text what happened; empty for none
 */
public record StatusLine(@NotNull Kind kind, @NotNull Component text) {

    /** What a status line says, with the colour and mark it is drawn in. */
    public enum Kind {
        /** The action succeeded. */
        SUCCESS(StyleColour.SUCCESS, "✔ "),
        /** The action failed or was refused. */
        ERROR(StyleColour.ERROR, "✘ "),
        /** The action succeeded, with something the player should know. */
        WARNING(StyleColour.WAITING, "! "),
        /** There is no line to show; its colour and mark are never drawn. */
        NONE(StyleColour.ERROR, "");

        private final @NotNull StyleColour colour;
        private final @NotNull String mark;

        Kind(@NotNull StyleColour colour, @NotNull String mark) {
            this.colour = colour;
            this.mark = mark;
        }
    }

    private static final @NotNull StatusLine NONE = new StatusLine(Kind.NONE, Component.empty());

    /** A line for an action that succeeded. */
    public static @NotNull StatusLine ok(@NotNull Component text) {
        return new StatusLine(Kind.SUCCESS, text);
    }

    /** A line for an action that failed. */
    public static @NotNull StatusLine error(@NotNull Component text) {
        return new StatusLine(Kind.ERROR, text);
    }

    /** A line for an action that succeeded but leaves something the player should know, in the waiting amber. */
    public static @NotNull StatusLine warn(@NotNull Component text) {
        return new StatusLine(Kind.WARNING, text);
    }

    /** No line: a screen shown with it shows no status line. */
    public static @NotNull StatusLine none() {
        return NONE;
    }

    /** Whether this is {@link #none()}, which shows nothing. */
    public boolean isNone() {
        return kind == Kind.NONE;
    }

    /**
     * A tick or a cross and the text, in the success or error colour.
     *
     * @throws IllegalStateException for {@link #none()}, which has nothing to show
     */
    public @NotNull Component component(@NotNull DialogStyle style) {
        if (isNone()) {
            throw new IllegalStateException("no status line to show");
        }
        return Component.text(kind.mark, style.colour(kind.colour)).append(text);
    }

    /**
     * The line as a dialog body, at the style's body width.
     *
     * @throws IllegalStateException for {@link #none()}, which has nothing to show
     */
    public @NotNull DialogBody body(@NotNull DialogStyle style) {
        return DialogBody.plainMessage(component(style), style.bodyWidth());
    }
}
