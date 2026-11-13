package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailSentenceMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull ScreenText<JailSentenceMenuSettings> text;
    private final @NotNull SentenceState state;
    private final @NotNull Player viewer;

    private JailSentenceMenu(
            @NotNull HomelandSecurity plugin,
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
            @NotNull HomelandSecurity plugin,
            @NotNull ScreenText<JailSentenceMenuSettings> text,
            @NotNull SentenceState state,
            @NotNull Player viewer
    ) {
        MenuNavigator.openRoot(viewer, new JailSentenceMenu(plugin, text, state, viewer));
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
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
