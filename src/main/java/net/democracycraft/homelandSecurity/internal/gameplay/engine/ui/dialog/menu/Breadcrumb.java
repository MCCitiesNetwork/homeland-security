package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.jetbrains.annotations.NotNull;

/**
 * The title of a dialog: the area, then {@code »}, then the subject.
 */
public final class Breadcrumb {

    private static final String SEPARATOR = " » ";

    private Breadcrumb() {
    }

    /**
     * The title for a screen. The area is shown in bold in the open colour and the subject in the
     * value colour. The area's text is used as given; the config upper-cases it.
     */
    public static @NotNull Component title(
            @NotNull DialogStyle style, @NotNull Component area, @NotNull Component subject) {
        return Component.text()
                .append(area.color(style.colour(StyleColour.OPEN)).decorate(TextDecoration.BOLD))
                .append(Component.text(SEPARATOR, NamedTextColor.DARK_GRAY))
                .append(subject.color(style.colour(StyleColour.VALUE)))
                .build();
    }
}
