package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form;

import org.jetbrains.annotations.NotNull;

/**
 * What a form read from one text box: the value, or a refusal that keeps what was typed so the
 * form can show it again.
 *
 * @param <T> the type of value the box holds
 */
public sealed interface Parsed<T> permits Parsed.Ok, Parsed.Refused {

    /**
     * The box held a value the form can use.
     *
     * @param value the value
     * @param <T>   the type of value
     */
    record Ok<T>(@NotNull T value) implements Parsed<T> {
    }

    /**
     * The box held something the form cannot use.
     *
     * @param typed exactly what the player typed
     * @param <T>   the type of value the box holds
     */
    record Refused<T>(@NotNull String typed) implements Parsed<T> {
    }
}
