package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Minigames, opened from Admin Tools: every minigame {@code /hs admin minigame list} shows, with its
 * player, its state and the time left, in the order the manager holds them.
 */
public class MinigameListMenu extends ListScreen<Minigame> {

    private final @NotNull AdminHost plugin;
    private final @NotNull ScreenText<MinigameListMenuSettings> text;

    private MinigameListMenu(@NotNull AdminHost plugin, @NotNull Player viewer, @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.text = new ScreenText<>(plugin.minigameListMenuConfig(), Map.of());
    }

    /** Opens Minigames on top of Admin Tools, on the first page. */
    static void open(@NotNull Player viewer, @NotNull AdminHost plugin) {
        MenuNavigator.open(viewer, new MinigameListMenu(plugin, viewer, ListView.FIRST));
    }

    @Override
    protected @NotNull Collection<Minigame> items() {
        return List.copyOf(plugin.minigameManager().allMinigames());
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
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<Minigame> page) {
        return Optional.of(text.text(text.settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.total()))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Minigame minigame) {
        return ListRow.text(text.text(text.settings().rowMiniMessage(), Map.of(
                "%player_name%", minigame.player().getName(),
                "%state%", stateLabel(text.settings(), minigame.state()),
                "%time%", DurationUtil.clock(minigame.remainingTimeSeconds()))));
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
