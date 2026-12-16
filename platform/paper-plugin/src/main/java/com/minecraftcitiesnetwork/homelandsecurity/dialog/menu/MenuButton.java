package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import org.jetbrains.annotations.NotNull;

/**
 * A button a menu has made but not yet put in a dialog, or {@link #none()}: no button at all.
 * {@link MenuDialogs#button} and {@link MenuDialogs#exit} make one; {@link MenuDialogs#screen} builds it
 * into the dialog and leaves out every none.
 * <p>
 * The button is built only there because its click has to reach the handler through the dialog's
 * own {@link ClickHandlers}, which do not exist until the dialog is made. A none has no label and no
 * handler, so it can never be drawn or clicked.
 */
public sealed interface MenuButton permits LiveButton, NoButton {

    /** No button: for an action that does not apply to this viewer, left out of the screen. */
    static @NotNull MenuButton none() {
        return NoButton.INSTANCE;
    }
}
