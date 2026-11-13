package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.Dialog;
import org.jetbrains.annotations.NotNull;

/**
 * A menu that builds its own dialog, through {@link MenuDialogs}.
 */
public interface MenuDialog {

    @NotNull Dialog build();
}
