package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * What {@link MenuNavigator#show} puts on screen while the screen it was asked for loads. Its text is
 * the style's. When the load fails with nothing under it, it shows only the failure line.
 * <p>
 * The one {@link MenuNavigator#act} puts up while an action runs cannot be left: it has no Back and
 * Escape does nothing, so the action's result always lands on the player. Its only button is the
 * client's own, which hides the window and leaves the trail as it is, so the result still lands.
 */
final class LoadingScreen implements NavigableMenu {

    private final @NotNull Supplier<DialogStyle> style;
    private final @NotNull Player viewer;
    private final boolean leavable;

    /** @param leavable false for the screen an action waits on, which has no way off but the result */
    LoadingScreen(@NotNull Supplier<DialogStyle> style, @NotNull Player viewer, boolean leavable) {
        this.style = style;
        this.viewer = viewer;
        this.leavable = leavable;
    }

    /** Whether Back, Close or Escape takes the player off this screen. */
    boolean leavable() {
        return leavable;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = style.get();
        Component title = subject().color(current.colour(StyleColour.VALUE));
        if (!leavable) {
            return MenuDialogs.waiting(title, MenuDialogs.text(current, current.loadingText()));
        }
        return MenuDialogs.screen(
                this,
                current,
                title,
                status,
                Collections.singletonList(status == null ? MenuDialogs.text(current, current.loadingText()) : null),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new LoadingScreen(style, viewer, leavable);
    }

    @Override
    public @NotNull Component subject() {
        return style.get().loadingTitle();
    }

    @Override
    public boolean isStandIn() {
        return true;
    }
}
