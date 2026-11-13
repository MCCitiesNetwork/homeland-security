package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list;

import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * What a {@link ListScreen} was asked to show: the find text, the choice made in each
 * {@link ListOption}, and the page. The screen keeps it across Back, page turns and Apply.
 *
 * @param find    the find box's text, trimmed
 * @param choices the chosen id of each option, by the option's key; an option not here shows its
 *                first choice
 * @param page    the page, from 1
 */
public record ListView(@NotNull String find, @NotNull Map<String, String> choices, int page) {

    /** Page 1, nothing typed, every option on its first choice. */
    public static final ListView FIRST = new ListView("", Map.of(), 1);

    public ListView {
        choices = Map.copyOf(choices);
    }

    /** Page 1, nothing typed, and {@code key} on {@code choice}. For a list that opens on a useful slice. */
    public static @NotNull ListView choosing(@NotNull String key, @NotNull String choice) {
        return new ListView("", Map.of(key, choice), 1);
    }

    /** The id chosen for the option {@code key}, or empty when none has been. */
    public @NotNull String choice(@NotNull String key) {
        return choices.getOrDefault(key, "");
    }

    /** The same view at {@code page}. */
    public @NotNull ListView atPage(int page) {
        return new ListView(find, choices, page);
    }

    /** The same view with {@code key} on {@code choice}, at page 1. */
    public @NotNull ListView with(@NotNull String key, @NotNull String choice) {
        Map<String, String> chosen = new HashMap<>(choices);
        chosen.put(key, choice);
        return new ListView(find, chosen, 1);
    }
}
