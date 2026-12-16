package com.minecraftcitiesnetwork.homelandsecurity.dialog.list;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ClickHandler;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * How a {@link ListScreen} shows one item: a row button, or a line of body text when the row opens
 * nothing for this viewer.
 *
 * @param label   the row's text, coloured part by part
 * @param tooltip shown on hover; empty for none
 * @param click   what clicking the row does; empty makes it a line of body text
 */
public record ListRow(@NotNull Component label, @NotNull Optional<Component> tooltip,
                      @NotNull Optional<ClickHandler> click) {

    /** A row that opens something. */
    public static @NotNull ListRow button(@NotNull Component label, @NotNull ClickHandler click) {
        return new ListRow(label, Optional.empty(), Optional.of(click));
    }

    /** A row that is only read, shown as body text. */
    public static @NotNull ListRow text(@NotNull Component label) {
        return new ListRow(label, Optional.empty(), Optional.empty());
    }

    /** The same row with {@code tooltip} on hover. */
    public @NotNull ListRow withTooltip(@NotNull Component tooltip) {
        return new ListRow(label, Optional.of(tooltip), click);
    }
}
