package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import io.papermc.paper.dialog.DialogResponseView;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * What a button does when a player clicks it. A click from anything but a player never reaches it.
 */
@FunctionalInterface
public interface ClickHandler {

    /**
     * @param player   who clicked
     * @param response what the dialog's inputs held when they did; read a text box with
     *                 {@link MenuDialogs#typed}
     */
    void click(@NotNull Player player, @NotNull DialogResponseView response);
}
