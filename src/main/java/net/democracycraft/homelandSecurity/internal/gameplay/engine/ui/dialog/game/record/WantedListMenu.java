package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.NameLookups;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One group of wanted players, in the order the board holds them, a page at a time.
 * <p>
 * A row opens the player's file for a viewer who may read other players' records, and the viewer's
 * own criminal record otherwise. For a viewer who may not read that record, the rows are
 * body text instead. Hovering a row lists what the player is still wanted for.
 * <p>
 * The list is cut from the board's own list when it opens, so turning a page asks the database for
 * nothing. Put back on the trail, as Back from a player's file does, it reads who is wanted again, as
 * the board does: clearing or jailing somebody takes them off it. The names are looked up a page at a
 * time, off the main thread, before the page shows, and kept for every page after.
 */
public class WantedListMenu extends ListScreen<CriminalRecord> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull WantedGroup group;
    private final @NotNull List<CriminalRecord> members;
    /** The names found so far. Shared by every page of the list, and only ever added to. */
    private final @NotNull Map<UUID, String> names;
    private final @NotNull WantedListMenuConfig config;

    private WantedListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull WantedGroup group,
            @NotNull List<CriminalRecord> members,
            @NotNull Map<UUID, String> names,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.group = group;
        this.members = members;
        this.names = names;
        this.config = new WantedListMenuConfig(plugin.getWantedListMenuConfig(),
                Map.of("%wanted_count%", String.valueOf(members.size())));
    }

    /**
     * Opens the players of one group on top of the board they were chosen from. Main thread.
     *
     * @param viewer the officer or detective looking at the list
     * @param plugin the plugin
     * @param group  which of the wanted players to list
     * @param wanted everyone the board holds
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull WantedGroup group,
            @NotNull List<CriminalRecord> wanted) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                named(new WantedListMenu(plugin, viewer, group, members(plugin, group, wanted), new HashMap<>(),
                        ListView.FIRST)));
    }

    /** The players of {@code group} among {@code wanted}, in the board's order. */
    private static @NotNull List<CriminalRecord> members(@NotNull HomelandSecurity plugin, @NotNull WantedGroup group,
                                                         @NotNull Collection<CriminalRecord> wanted) {
        return wanted.stream().filter(record -> group.contains(plugin, record)).toList();
    }

    /** {@code menu}, once the names on its page are looked up. Main thread. */
    private static @NotNull Pending<NameLookups.Found<UUID>> named(@NotNull WantedListMenu menu) {
        return new Pending<>(NameLookups.lookUpPlayers(menu.plugin, menu.unresolved()), found -> {
            menu.names.putAll(found.keptAs(PlayerNames.unknownName()));
            return Opening.screen(menu);
        });
    }

    /** Reads who is wanted again, then shows this group as it stands now, on the same page. */
    @Override
    public @NotNull Reload reload(@NotNull Player player) {
        return Reload.of(plugin, player, new Pending<>(plugin.getPlayerRecordManager().findWantedCriminalRecords(),
                wanted -> Opening.then(named(new WantedListMenu(plugin, viewer, group,
                        members(plugin, group, wanted), names, view)))));
    }

    /**
     * The players on this page whose names are not known yet. Online players are named on the way,
     * from the server, so only offline ones are left to look up.
     */
    private @NotNull Set<UUID> unresolved() {
        Set<UUID> unresolved = new LinkedHashSet<>();
        for (CriminalRecord record : shown().items()) {
            UUID playerId = record.getOwnerUniqueIdentifier();
            if (names.containsKey(playerId)) {
                continue;
            }
            Player online = plugin.getServer().getPlayer(playerId);
            if (online != null) {
                names.put(playerId, online.getName());
            } else {
                unresolved.add(playerId);
            }
        }
        return unresolved;
    }

    /** Looks up the names on the page being turned to before showing it, and keeps them. */
    @Override
    protected void showAt(@NotNull Player player, @NotNull ListScreen<CriminalRecord> next) {
        WantedListMenu menu = (WantedListMenu) next;
        replaceAfterLookup(plugin, player, menu, menu.unresolved(), menu.names::putAll);
    }

    @Override
    protected @NotNull ListScreen<CriminalRecord> at(@NotNull ListView view) {
        return new WantedListMenu(plugin, viewer, group, members, names, view);
    }

    @Override
    protected @NotNull Collection<CriminalRecord> items() {
        return members;
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return config;
    }

    /** The board's gate: what {@code /hs wanted} and Home's Most Wanted ask. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return WantedBoardMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        Map<String, String> count = Map.of("%count%", String.valueOf(members.size()));
        return config.text(switch (group) {
            case ONLINE -> config.settings().onlineSubject();
            case OFFLINE -> config.settings().offlineSubject();
            case ALL -> config.settings().allSubject();
        }, count);
    }

    @Override
    protected @NotNull Component emptyLine() {
        return config.text(config.settings().noWantedMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull CriminalRecord record) {
        Map<String, String> values = rowPlaceholders(record);
        Component label = config.text(config.settings().wantedEntryMiniMessage(), values);
        if (!CriminalRecordMenu.mayRead(viewer, record)) {
            return ListRow.text(label);
        }
        String playerName = nameOf(record);
        // Each screen asks its own gate when it is placed, so a node lost since the row was built
        // closes the dialog.
        return ListRow.button(label, (player, _) -> MenuNavigator.show(plugin, player, MenuNavigator.Placement.ON_TOP,
                Pending.now(PlayerFileMenu.fileOrRecord(player, plugin, record, playerName))))
                .withTooltip(config.chargesTooltip(values, WantedChargeLedger.outstandingReasons(record)));
    }

    private @NotNull String nameOf(@NotNull CriminalRecord record) {
        UUID playerId = record.getOwnerUniqueIdentifier();
        return PlayerNames.displayName(playerId, names.get(playerId));
    }

    private @NotNull Map<String, String> rowPlaceholders(@NotNull CriminalRecord record) {
        return Map.of(
                "%player_name%", nameOf(record),
                "%wanted_level%", String.valueOf(record.getWantedLevel()));
    }
}
