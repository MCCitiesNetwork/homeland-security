package com.minecraftcitiesnetwork.homelandsecurity.dialog.nav;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.StyleColour;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
    public @NotNull Dialog render(@NotNull StatusLine status) {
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
                List.of(status.isNone() ? MenuDialogs.text(current, current.loadingText()) : MenuDialogs.noLine()),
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
