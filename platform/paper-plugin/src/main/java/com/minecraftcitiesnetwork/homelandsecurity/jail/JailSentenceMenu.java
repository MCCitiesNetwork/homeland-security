package com.minecraftcitiesnetwork.homelandsecurity.jail;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Shows a prisoner's active sentence: whether the clock is running, the time left, and where and
 * why. It changes nothing.
 * <p>
 * The values are read when the screen is opened; opening it again reads the time left again.
 */
public class JailSentenceMenu implements NavigableMenu {

    /**
     * The sentence clock's state when the screen was opened.
     */
    public enum SentenceState {
        SERVING,
        PAUSED,
        FUGITIVE
    }

    private final @NotNull JailHost plugin;
    private final @NotNull ScreenText<JailSentenceMenuSettings> text;
    private final @NotNull SentenceState state;
    private final @NotNull Player viewer;

    private JailSentenceMenu(
            @NotNull JailHost plugin,
            @NotNull ScreenText<JailSentenceMenuSettings> text,
            @NotNull SentenceState state,
            @NotNull Player viewer
    ) {
        this.plugin = plugin;
        this.text = text;
        this.state = state;
        this.viewer = viewer;
    }

    /**
     * Opens the sentence screen as the start of a new trail.
     *
     * @param text the screen's text, with the prisoner and the sentence bound
     */
    public static void open(
            @NotNull JailHost plugin,
            @NotNull ScreenText<JailSentenceMenuSettings> text,
            @NotNull SentenceState state,
            @NotNull Player viewer
    ) {
        MenuNavigator.openRoot(viewer, new JailSentenceMenu(plugin, text, state, viewer));
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        JailSentenceMenuSettings settings = text.settings();
        String stateLine = switch (state) {
            case SERVING -> settings.statusServingMiniMessage();
            case PAUSED -> settings.statusPausedMiniMessage();
            case FUGITIVE -> settings.statusFugitiveMiniMessage();
        };
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        MenuDialogs.text(current, text.text(stateLine)),
                        MenuDialogs.text(current, text.text(settings.remainingLineMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.infoLineMiniMessage()))),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new JailSentenceMenu(plugin, text, state, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }
}
