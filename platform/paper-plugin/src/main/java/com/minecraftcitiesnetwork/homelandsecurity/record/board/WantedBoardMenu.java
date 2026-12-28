package com.minecraftcitiesnetwork.homelandsecurity.record.board;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Who is wanted, split into who is online, who is offline, and everyone.
 */
public class WantedBoardMenu implements NavigableMenu {

    /** The node {@code /hs wanted} and Home's Most Wanted ask for, which the screens under this one share. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.WANTED_VIEW;

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull List<CriminalRecord> wanted;
    private final @NotNull ScreenText<WantedListMenuSettings> text;

    private WantedBoardMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull List<CriminalRecord> wanted) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.wanted = wanted;
        this.text = new ScreenText<>(plugin.wantedListMenuConfig(),
                Map.of("%wanted_count%", String.valueOf(wanted.size())));
    }

    /** Loads who is wanted, then opens the board where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, load(viewer, plugin));
    }

    /** Who is wanted, and the board that shows them. */
    private static @NotNull Pending<List<CriminalRecord>> load(@NotNull Player viewer, @NotNull RecordHost plugin) {
        return new Pending<>(plugin.playerRecordManager().findWantedCriminalRecords(),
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
    public @NotNull Optional<Reload> reload(@NotNull Player player) {
        return Optional.of(Reload.of(plugin, player, load(viewer, plugin)));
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(wanted.isEmpty()
                        ? MenuDialogs.text(current, text.text(text.settings().nothingMiniMessage()))
                        : MenuDialogs.noLine()),
                List.of(),
                groupButtons(current),
                MenuDialogs.backExit(current, viewer));
    }

    /** One button per group with somebody in it. */
    private @NotNull List<MenuButton> groupButtons(@NotNull DialogStyle current) {
        List<MenuButton> buttons = new ArrayList<>();
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        for (WantedGroup group : WantedGroup.values()) {
            int count = (int) wanted.stream().filter(record -> group.contains(visibility, viewer, record)).count();
            if (count == 0) {
                continue;
            }
            buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, label(group, count),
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
