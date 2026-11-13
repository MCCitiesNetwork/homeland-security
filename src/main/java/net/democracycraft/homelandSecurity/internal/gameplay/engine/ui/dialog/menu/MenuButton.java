package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.registry.data.dialog.ActionButton;
import org.jetbrains.annotations.NotNull;

/**
 * A button a menu has made but not yet put in a dialog. {@link MenuDialogs#button} and
 * {@link MenuDialogs#exit} make one; {@link MenuDialogs#screen} builds it into the dialog.
 * <p>
 * The button is built only there because its click has to reach the handler through the dialog's
 * own {@link ClickHandlers}, which do not exist until the dialog is made.
 */
public final class MenuButton {

    private final @NotNull ActionButton.Builder builder;
    private final @NotNull ClickHandler handler;

    MenuButton(@NotNull ActionButton.Builder builder, @NotNull ClickHandler handler) {
        this.builder = builder;
        this.handler = handler;
    }

    @NotNull ActionButton.Builder builder() {
        return builder;
    }

    /** What a click runs. */
    @NotNull ClickHandler handler() {
        return handler;
    }
}
