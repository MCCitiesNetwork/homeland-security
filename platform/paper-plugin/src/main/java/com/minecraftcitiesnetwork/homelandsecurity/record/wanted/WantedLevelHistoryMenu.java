package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerActionConfirmMenu;

/**
 * A player's wanted points, newest first: the ones they still answer for, or, in its other view, the
 * ones they no longer do.
 * <p>
 * Who filed each point is looked up when the screen opens, for every point on the record, so turning
 * a page or switching view asks for no more names. A filer recorded as text ({@code player:Steve},
 * {@code system:case-solved}) is shown as it is.
 */
public class WantedLevelHistoryMenu extends ListScreen<WantedLevelHistoryEntryDto> {

    private static final @NotNull Comparator<WantedLevelHistoryEntryDto> NEWEST_FIRST =
            Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs).reversed();

    /** Which of the player's points the screen lists. */
    public enum View {
        /** What they are wanted for now: the points the next sentence is added up from. */
        OUTSTANDING,
        /** What they no longer answer for: served, removed or cleared. */
        PAST;

        /** The view the switch button leads to. */
        @NotNull View other() {
            return this == OUTSTANDING ? PAST : OUTSTANDING;
        }
    }

    private final @NotNull RecordHost plugin;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull View showing;
    /** Filers' names by the identifier the point stores them under. */
    private final @NotNull Map<String, String> resolvedActorNames;
    private final @NotNull ScreenText<WantedLevelHistoryMenuSettings> text;

    private WantedLevelHistoryMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull View showing,
            @NotNull Map<String, String> resolvedActorNames,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.showing = showing;
        this.resolvedActorNames = resolvedActorNames;
        this.text = new ScreenText<>(plugin.wantedLevelHistoryMenuConfig(), Map.of("%player_name%", playerName));
    }

    /**
     * Looks up who filed the record's points, then opens the outstanding ones where {@code placement}
     * says.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull RecordHost plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull MenuNavigator.Placement placement
    ) {
        List<String> identifiers = actorsOf(Stream.concat(WantedChargeLedger.outstandingEntries(criminalRecord).stream(),
                WantedChargeLedger.pastEntries(criminalRecord).stream()).toList());
        MenuNavigator.show(plugin, viewer, placement, NameLookups.actors(plugin::profileService, plugin::homelandDatabase, identifiers),
                names -> Opening.screen(new WantedLevelHistoryMenu(plugin, viewer, criminalRecord, playerName,
                        View.OUTSTANDING, names, ListView.FIRST)));
    }

    /** Who filed these points, for the lookup of their names. A point with no actor names nobody. */
    static @NotNull List<String> actorsOf(@NotNull List<WantedLevelHistoryEntryDto> entries) {
        return entries.stream().map(WantedLevelHistoryEntryDto::actorIdentifier).flatMap(Optional::stream).toList();
    }

    @Override
    protected @NotNull ListScreen<WantedLevelHistoryEntryDto> at(@NotNull ListView view) {
        return new WantedLevelHistoryMenu(plugin, viewer, criminalRecord, playerName, showing, resolvedActorNames, view);
    }

    /**
     * The points the view lists. Which view a point belongs to is the charge ledger's to say, so a
     * point is on exactly one of them.
     */
    @Override
    protected @NotNull Collection<WantedLevelHistoryEntryDto> items() {
        return showing == View.OUTSTANDING
                ? WantedChargeLedger.outstandingEntries(criminalRecord)
                : WantedChargeLedger.pastEntries(criminalRecord);
    }

    @Override
    protected @NotNull ListQuery<WantedLevelHistoryEntryDto> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(), NEWEST_FIRST, view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    /** {@link CriminalRecordMenu#mayRead}: the record's own gate, since this screen shows part of it. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CriminalRecordMenu.mayRead(player, criminalRecord);
    }

    @Override
    public @NotNull Component subject() {
        WantedLevelHistoryMenuSettings settings = text.settings();
        return text.text(showing == View.PAST ? settings.pastTitleSubject() : settings.titleSubject());
    }

    @Override
    protected @NotNull Component emptyLine() {
        WantedLevelHistoryMenuSettings settings = text.settings();
        return text.text(showing == View.PAST ? settings.noPastMessageMiniMessage() : settings.noHistoryMessageMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull WantedLevelHistoryEntryDto entry) {
        WantedEntryPlaceholders values = WantedEntryPlaceholders.of(
                plugin, criminalRecord, playerName, entry, resolvedActorNames);
        WantedLevelHistoryMenuSettings settings = text.settings();
        String template = showing == View.PAST ? settings.pastEntryMiniMessage() : settings.historyEntryMiniMessage();
        Component label = text.text(MiniMessageUtil.composeTemplate(template, values.fragments()), values.placeholders());
        return ListRow.button(label, (player, _) ->
                WantedEntryMenu.open(player, plugin, criminalRecord, playerName, entry, resolvedActorNames));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        WantedLevelHistoryMenuSettings settings = text.settings();
        return List.of(
                trackButton(style),
                MenuDialogs.button(style, ButtonRole.SETTING,
                        text.text(showing == View.PAST ? settings.outstandingLabel() : settings.pastLabel()),
                        (player, _) -> MenuNavigator.replace(player, new WantedLevelHistoryMenu(plugin, player,
                                criminalRecord, playerName, showing.other(), resolvedActorNames, ListView.FIRST))));
    }

    /**
     * Opens the Track or Stop tracking confirmation, as the player file does. Left out for anyone who
     * is not an officer, and on an officer's own record.
     */
    private @NotNull MenuButton trackButton(@NotNull DialogStyle style) {
        UUID targetId = criminalRecord.ownerUniqueIdentifier();
        if (!trackable(viewer) || !PlayerActionConfirmMenu.offersTrack(plugin, viewer, targetId)) {
            return MenuButton.none();
        }
        boolean stops = PlayerActionConfirmMenu.trackKind(plugin, viewer, targetId) == PlayerActionConfirmMenu.Kind.STOP_TRACK;
        WantedLevelHistoryMenuSettings settings = text.settings();
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(stops ? settings.stopTrackLabel() : settings.trackLabel()),
                viewer, this::trackable, (player, _) -> track(player));
    }

    /** The permission and not being the target: what a lost permission closes the dialog for. */
    private boolean trackable(@NotNull Player player) {
        return HomelandSecurityPermission.OFFICER.has(player)
                && !player.getUniqueId().equals(criminalRecord.ownerUniqueIdentifier());
    }

    /**
     * Stopping a track always applies; starting one needs them online and tracking switched on. That
     * is live state and can have changed since the screen was built, so a click that finds it gone
     * shows this screen again with the line the confirmation would give, never a closed dialog.
     */
    private void track(@NotNull Player player) {
        UUID targetId = criminalRecord.ownerUniqueIdentifier();
        PlayerActionConfirmMenu.Kind kind = PlayerActionConfirmMenu.trackKind(plugin, player, targetId);
        Optional<String> refusal = kind == PlayerActionConfirmMenu.Kind.TRACK
                ? PlayerActionConfirmMenu.trackRefusal(plugin, player, targetId)
                : Optional.empty();
        if (refusal.isPresent()) {
            MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(refusal.orElseThrow())));
            return;
        }
        PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName, kind);
    }
}
