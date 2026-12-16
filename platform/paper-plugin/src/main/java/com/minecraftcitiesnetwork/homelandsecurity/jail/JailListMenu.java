package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.RecaptureSentence;

/**
 * The jails an officer can send a suspect to. Picking one opens the jailing form for that jail.
 */
public class JailListMenu extends ListScreen<Region> {

    private final @NotNull JailHost plugin;
    private final @NotNull Player targetPlayer;
    private final @NotNull List<Region> jailRegions;
    private final @NotNull ScreenText<JailListMenuSettings> text;

    private JailListMenu(
            @NotNull JailHost plugin,
            @NotNull Player viewer,
            @NotNull Player targetPlayer,
            @NotNull List<Region> jailRegions,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.jailRegions = jailRegions;
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().jailListMenuConfig(),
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
            @NotNull JailHost plugin,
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
                text.text(text.settings().jailItemButtonMiniMessage(), Map.of("%jail_name%", jail.identifier())),
                (player, _) -> openConfirmMenu(player, jail));
    }

    /**
     * Opens the jailing form, with the target's criminal record read first. The record gives the
     * pre-filled reason and time, and a dialog is built in one go, so both have to exist first.
     * A record that will not load must not block an arrest: the officer still gets the form, only
     * without the suggestions.
     */
    private void openConfirmMenu(@NotNull Player officer, @NotNull Region jail) {
        CompletableFuture<Optional<CriminalRecord>> record = plugin.playerRecordManager()
                .getOrCreateCriminalRecord(targetPlayer.getUniqueId())
                .handle((loaded, failure) -> failure == null ? Optional.ofNullable(loaded) : Optional.empty());
        MenuNavigator.show(plugin, officer, MenuNavigator.Placement.ON_TOP, record,
                loaded -> Opening.screen(loaded.map(found -> confirmMenu(jail, found))
                        .orElseGet(() -> confirmMenu(jail))));
    }

    /** The form for a target whose record could not be read. Built on the main thread: the fugitive check reads the suspect. */
    private @NotNull JailConfirmMenu confirmMenu(@NotNull Region jail) {
        return RecaptureSentence.of(plugin.jailingManager(), targetPlayer)
                .map(recapture -> JailConfirmMenu.of(plugin, targetPlayer, jail, 0, OptionalLong.empty(), List.of(), recapture))
                .orElseGet(() -> JailConfirmMenu.of(plugin, targetPlayer, jail, 0, OptionalLong.empty(), List.of()));
    }

    /** Built on the main thread: the fugitive check reads the suspect. */
    private @NotNull JailConfirmMenu confirmMenu(@NotNull Region jail, @NotNull CriminalRecord record) {
        long charged = OutstandingSentence.minutes(record, plugin.jailMenuConfigProvider());
        List<String> reasons = plugin.jailingManager().getOutstandingWantedReasons(record);
        return RecaptureSentence.of(plugin.jailingManager(), targetPlayer)
                .map(recapture -> JailConfirmMenu.of(plugin, targetPlayer, jail, record.wantedLevel(),
                        OptionalLong.of(charged), reasons, recapture))
                .orElseGet(() -> JailConfirmMenu.of(plugin, targetPlayer, jail, record.wantedLevel(), OptionalLong.of(charged), reasons));
    }
}
