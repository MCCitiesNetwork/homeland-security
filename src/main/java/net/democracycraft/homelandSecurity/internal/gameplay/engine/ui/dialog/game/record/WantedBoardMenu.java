package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Who is wanted, split into who is online, who is offline, and everyone.
 */
public class WantedBoardMenu implements NavigableMenu {

    /** The node {@code /hs wanted} and Home's Most Wanted ask for, which the screens under this one share. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.WANTED_VIEW;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull List<CriminalRecord> wanted;
    private final @NotNull ScreenText<WantedListMenuSettings> text;

    private WantedBoardMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull List<CriminalRecord> wanted) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.wanted = wanted;
        this.text = new ScreenText<>(plugin.getWantedListMenuConfig(),
                Map.of("%wanted_count%", String.valueOf(wanted.size())));
    }

    /** Loads who is wanted, then opens the board where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, load(viewer, plugin));
    }

    /** Who is wanted, and the board that shows them. */
    private static @NotNull Pending<List<CriminalRecord>> load(@NotNull Player viewer, @NotNull HomelandSecurity plugin) {
        return new Pending<>(plugin.getPlayerRecordManager().findWantedCriminalRecords(),
                wanted -> Opening.screen(new WantedBoardMenu(plugin, viewer, List.copyOf(wanted))));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedBoardMenu(plugin, viewer, wanted);
    }

    /**
     * A board put back on the trail, as Back from a list does, reads who is wanted again: filing a
     * charge or jailing somebody changes the board.
     */
    @Override
    public @NotNull Reload reload(@NotNull Player player) {
        return Reload.of(plugin, player, load(viewer, plugin));
    }

    /** What {@code /hs wanted} and Home's Most Wanted ask. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                Collections.singletonList(MenuDialogs.text(current,
                        wanted.isEmpty() ? text.text(text.settings().nothingMiniMessage()) : null)),
                List.of(),
                groupButtons(current),
                MenuDialogs.backExit(current, viewer));
    }

    /** One button per group with somebody in it. */
    private @NotNull List<MenuButton> groupButtons(@NotNull DialogStyle current) {
        List<MenuButton> buttons = new ArrayList<>();
        for (WantedGroup group : WantedGroup.values()) {
            int count = (int) wanted.stream().filter(record -> group.contains(plugin, record)).count();
            if (count == 0) {
                continue;
            }
            buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, label(group, count), null,
                    (player, _) -> WantedListMenu.open(player, plugin, group, wanted)));
        }
        return buttons;
    }

    private @NotNull Component label(@NotNull WantedGroup group, int count) {
        Map<String, String> placeholders = Map.of("%count%", String.valueOf(count));
        WantedListMenuSettings settings = text.settings();
        return text.text(switch (group) {
            case ONLINE -> settings.onlineLabel();
            case OFFLINE -> settings.offlineLabel();
            case ALL -> settings.allLabel();
        }, placeholders);
    }
}
