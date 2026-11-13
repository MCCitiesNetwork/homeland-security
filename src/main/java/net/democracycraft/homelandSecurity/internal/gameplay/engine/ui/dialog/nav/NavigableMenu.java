package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialog;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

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
public interface NavigableMenu extends MenuDialog {

    /**
     * Rebuilds this screen from current game state, keeping the view state it holds now - the page
     * it sits on, the query it was filtered by, whatever the player had set up before they left it.
     *
     * @return an equivalent screen reading current state; never this same instance
     */
    @NotNull NavigableMenu reopen();

    /**
     * What this screen is about. The screen above it names this on its back button.
     */
    @NotNull Component subject();

    /**
     * Whether this screen only asks the player to confirm an action. A confirmation is dropped from
     * the trail when the action completes.
     */
    default boolean isConfirmation() {
        return false;
    }

    /**
     * Whether this screen only stands in for another while it loads or while an action runs: the
     * loading screen. {@link MenuNavigator#onTrail} passes over it, since the screen it stands in for
     * is put back before anything lands.
     */
    default boolean isStandIn() {
        return false;
    }

    /**
     * Whether {@code player} may still use this screen: the permission gate. Asked when the navigator
     * places the screen, and before every click on a button the screen draws through
     * {@code MenuDialogs.screen}, except its exit, since a node can go while the screen sits open. A
     * player who may not has the dialog closed: the screen is not shown, or the click does nothing. A
     * handler never asks this itself, and a button that opens a screen never asks the target's; a
     * handler re-checks only state that can go stale, such as a case that has left play. True by
     * default.
     */
    default boolean permitted(@NotNull Player player) {
        return true;
    }

    /**
     * This screen's dialog, with {@code status} first in the body. The navigator holds the status
     * line of the screen it shows and passes it here; a screen keeps no status of its own.
     *
     * @param status the result of the last action, or {@code null} for none
     */
    @NotNull Dialog render(@Nullable StatusLine status);

    /** This screen's dialog with no status line. */
    @Override
    default @NotNull Dialog build() {
        return render(null);
    }

    /**
     * Puts this screen in front of the player, with {@code status} at the top. Renders it straight
     * away: a screen holds everything it displays by the time it is placed.
     */
    default void showTo(@NotNull Player player, @Nullable StatusLine status) {
        player.showDialog(render(status));
    }

    /**
     * What this screen reads again, off the main thread, when it is shown again: the load and how to
     * build the screen from it. {@code null}, the default, shows {@link #reopen()} as it is.
     * <p>
     * For a screen whose contents live outside the plugin's memory, such as the steps menu, which
     * asks the progress ledger whether each step is done. When Back, a refresh or the end of an action
     * puts the screen on top again, the navigator shows the loading screen in its place while the
     * load runs, and then the screen it builds, only if the player is still on the loading screen. A
     * load that fails is logged and shows the screen as it was, under the load-failed line. Called on
     * the main thread, on the instance {@link #reopen()} returned.
     */
    default @Nullable Reload reload(@NotNull Player player) {
        return null;
    }

    /**
     * A screen's {@link #reload}.
     *
     * @param plugin  runs the end of the load on the main thread and logs a failure
     * @param loading what stands in for the screen while it loads
     * @param failed  the line a failed load shows the screen under
     * @param pending the load, and the screen built from it
     */
    record Reload(@NotNull Plugin plugin, @NotNull NavigableMenu loading, @NotNull Supplier<StatusLine> failed,
                  @NotNull Pending<?> pending) {

        /** {@code pending} under the style's loading screen and load-failed line. */
        public static @NotNull Reload of(@NotNull HomelandSecurity plugin, @NotNull Player player,
                                         @NotNull Pending<?> pending) {
            return new Reload(plugin, MenuNavigator.loadingScreen(plugin, player), MenuNavigator.failedLoad(plugin),
                    pending);
        }
    }
}
