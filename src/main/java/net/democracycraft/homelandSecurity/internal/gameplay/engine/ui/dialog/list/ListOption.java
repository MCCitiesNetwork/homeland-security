package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * One option a {@link ListScreen} offers above its rows, such as a period, a result or a sort. It is
 * shown as a choice of one, read on Apply into the {@link ListView}, and turned into filters by the
 * screen's {@link ListScreen#query}.
 *
 * @param key     the input's id, and the option's key in {@link ListView#choices()}
 * @param label   the input's label
 * @param choices what can be chosen, in order; at least one
 */
public record ListOption(@NotNull String key, @NotNull Component label, @NotNull List<Choice> choices) {

    public ListOption {
        choices = List.copyOf(choices);
        if (choices.isEmpty()) {
            throw new IllegalArgumentException("option " + key + " has no choices");
        }
    }

    /**
     * One thing an option can be set to.
     *
     * @param id    the id stored in the view; never shown
     * @param label what the player sees
     */
    public record Choice(@NotNull String id, @NotNull Component label) {
    }

    /** The id of the choice {@code view} has made, or of the first choice when it names none of these. */
    public @NotNull String chosen(@NotNull ListView view) {
        String id = view.choice(key);
        for (Choice choice : choices) {
            if (choice.id().equals(id)) {
                return id;
            }
        }
        return choices.getFirst().id();
    }
}
