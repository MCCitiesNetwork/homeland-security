package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A menu that can put itself back on screen.
 * <p>
 * Back navigation used to be each screen's own guess: every child hardcoded a constructor call for
 * the parent it assumed it had been opened from. A screen reachable from two places could only
 * return to one, and every child had to carry its parent's page number down as a constructor
 * argument - under three different names - or the player landed back on page one.
 * <p>
 * {@link MenuNavigator} keeps the trail instead, and asks the screen underneath to rebuild itself.
 * Rebuilding rather than re-showing the old instance is the point: every list screen copies its
 * contents in its constructor, and clues and suspects change while a case is worked, so a cached
 * instance would show a detective the list as it stood before they collected the clue.
 */
public interface NavigableMenu {

    /**
     * Rebuilds this screen from current game state, keeping the view state it holds now - the page
     * it sits on, the query it was filtered by, whatever the player had set up before they left it.
     *
     * @return an equivalent screen reading current state; never this same instance
     */
    @NotNull NavigableMenu reopen();

    /**
     * Puts this screen in front of the player. The default renders it straight away, which is right
     * for any screen that already holds everything it displays.
     * <p>
     * A screen that has to resolve its contents off the main thread overrides this and shows itself
     * once they land - the steps menu asks the progress ledger whether each step is done. Such a
     * screen returns itself from {@link #reopen()} and does its refreshing here instead, so going
     * back to it re-asks rather than redisplaying an answer from before.
     */
    default void showTo(@NotNull Player player) {
        Dialog dialog = DialogFactory.create(this);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
