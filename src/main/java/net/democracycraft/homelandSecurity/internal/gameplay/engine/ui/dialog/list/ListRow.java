package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ClickHandler;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * How a {@link ListScreen} shows one item: a row button, or a line of body text when the row opens
 * nothing for this viewer.
 *
 * @param label   the row's text, coloured part by part
 * @param tooltip shown on hover; {@code null} for none
 * @param click   what clicking the row does; {@code null} makes it a line of body text
 */
public record ListRow(@NotNull Component label, @Nullable Component tooltip, @Nullable ClickHandler click) {

    /** A row that opens something. */
    public static @NotNull ListRow button(@NotNull Component label, @NotNull ClickHandler click) {
        return new ListRow(label, null, click);
    }

    /** A row that is only read, shown as body text. */
    public static @NotNull ListRow text(@NotNull Component label) {
        return new ListRow(label, null, null);
    }

    /** The same row with {@code tooltip} on hover. */
    public @NotNull ListRow withTooltip(@Nullable Component tooltip) {
        return new ListRow(label, tooltip, click);
    }
}
