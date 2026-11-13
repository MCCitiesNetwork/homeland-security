package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.Jailers;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.RecaptureSentence;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The jails an officer can send a suspect to. Picking one opens the jailing form for that jail.
 */
public class JailListMenu extends ListScreen<Region> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player targetPlayer;
    private final @NotNull List<Region> jailRegions;
    private final @NotNull ScreenText<JailListMenuSettings> text;

    private JailListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull Player targetPlayer,
            @NotNull List<Region> jailRegions,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.jailRegions = jailRegions;
        this.text = new ScreenText<>(plugin.getJailMenuConfigProvider().getJailListMenuConfig(),
                Map.of("%player_name%", targetPlayer.getName()));
    }

    /**
     * Opens the jail list for {@code targetPlayer}, where {@code placement} says: the start of a new
     * trail for a command, on top of the player file for staff.
     *
     * @param officer      who is jailing
     * @param targetPlayer the suspect
     * @param jailRegions  the jails to choose from
     */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player officer,
            @NotNull Player targetPlayer,
            @NotNull List<Region> jailRegions,
            @NotNull MenuNavigator.Placement placement
    ) {
        MenuNavigator.show(plugin, officer, placement, Pending.now(
                new JailListMenu(plugin, officer, targetPlayer, List.copyOf(jailRegions), ListView.FIRST)));
    }

    @Override
    protected @NotNull Collection<Region> items() {
        return jailRegions;
    }

    /** Only somebody who may jail picks a jail. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return Jailers.mayJail(player);
    }

    @Override
    protected @NotNull ListScreen<Region> at(@NotNull ListView view) {
        return new JailListMenu(plugin, viewer, targetPlayer, jailRegions, view);
    }

    /** The jails in the order the region manager gave them. */
    @Override
    protected @NotNull ListQuery<Region> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(), ListQuery.keepOrder(), view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noJailsMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull Region jail) {
        return ListRow.button(
                text.text(text.settings().jailItemButtonMiniMessage(), Map.of("%jail_name%", jail.getIdentifier())),
                (player, _) -> openConfirmMenu(player, jail));
    }

    /**
     * Opens the jailing form, with the target's criminal record read first. The record gives the
     * pre-filled reason and time, and a dialog is built in one go, so both have to exist first.
     * A record that will not load must not block an arrest: the officer still gets the form, only
     * without the suggestions.
     */
    private void openConfirmMenu(@NotNull Player officer, @NotNull Region jail) {
        CompletableFuture<@Nullable CriminalRecord> record = plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(targetPlayer.getUniqueId())
                .handle((loaded, failure) -> failure == null ? loaded : null);
        MenuNavigator.show(plugin, officer, MenuNavigator.Placement.ON_TOP, record,
                loaded -> Opening.screen(confirmMenu(jail, loaded)));
    }

    /** Built on the main thread: the fugitive check reads the suspect. */
    private @NotNull JailConfirmMenu confirmMenu(
            @NotNull Region jail, @Nullable CriminalRecord record) {
        RecaptureSentence recaptureSentence = RecaptureSentence.of(plugin.getJailingManager(), targetPlayer).orElse(null);
        if (record == null) {
            return JailConfirmMenu.of(plugin, targetPlayer, jail, 0, 0L, List.of(), recaptureSentence);
        }
        return JailConfirmMenu.of(plugin, targetPlayer, jail, record.getWantedLevel(), chargedMinutes(record),
                plugin.getJailingManager().getOutstandingWantedReasons(record), recaptureSentence);
    }

    /** The minutes the target's outstanding charges add up to: the time the form starts with. */
    private long chargedMinutes(@NotNull CriminalRecord record) {
        return WantedChargeLedger.outstandingSentenceMinutes(record, WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig()));
    }
}
