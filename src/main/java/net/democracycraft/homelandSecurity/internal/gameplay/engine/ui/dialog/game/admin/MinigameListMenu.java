package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin.MinigameListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Minigames, opened from Admin Tools: every minigame {@code /hs admin minigame list} shows, with its
 * player, its state and the time left, in the order the manager holds them.
 */
public class MinigameListMenu extends ListScreen<Minigame> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull ScreenText<MinigameListMenuSettings> text;

    private MinigameListMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer, @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.text = new ScreenText<>(plugin.getMinigameListMenuConfig(), Map.of());
    }

    /** Opens Minigames on top of Admin Tools, on the first page. */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        MenuNavigator.open(viewer, new MinigameListMenu(plugin, viewer, ListView.FIRST));
    }

    @Override
    protected @NotNull Collection<Minigame> items() {
        return List.copyOf(plugin.getMinigameManager().getAllMinigames());
    }

    @Override
    protected @NotNull ListScreen<Minigame> at(@NotNull ListView view) {
        return new MinigameListMenu(plugin, viewer, view);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    /** Admin Tools' Minigames button's rule. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return AdminTool.MINIGAMES.permitted(player::hasPermission);
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().emptyMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<Minigame> page) {
        return text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Minigame minigame) {
        return ListRow.text(text.text(text.settings().rowMiniMessage(), Map.of(
                "%player_name%", minigame.getPlayer().getName(),
                "%state%", stateLabel(text.settings(), minigame.getState()),
                "%time%", DurationUtil.clock(minigame.getRemainingTimeSeconds()))));
    }

    private static @NotNull String stateLabel(@NotNull MinigameListMenuSettings settings, @NotNull MinigameState state) {
        return switch (state) {
            case PENDING -> settings.pendingState();
            case RUNNING -> settings.runningState();
            case PAUSED -> settings.pausedState();
            case COMPLETED -> settings.completedState();
            case TIMED_OUT -> settings.timedOutState();
            case CANCELLED -> settings.cancelledState();
            case FORCED_WIN -> settings.forcedWinState();
            case FORCED_LOSS -> settings.forcedLossState();
        };
    }
}
