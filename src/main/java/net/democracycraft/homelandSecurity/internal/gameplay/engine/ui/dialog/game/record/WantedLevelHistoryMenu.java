package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedLevelHistoryMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.NameLookups;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A player's wanted points, newest first: the ones they still answer for, or, in its other view, the
 * ones they no longer do.
 * <p>
 * Who filed each point is looked up when the screen opens, for every point on the record, so turning
 * a page or switching view asks for no more names. A filer recorded as text ({@code player:Steve},
 * {@code system:case-solved}) is shown as it is.
 */
public class WantedLevelHistoryMenu extends ListScreen<WantedLevelHistoryEntryDto> {

    private static final Comparator<WantedLevelHistoryEntryDto> NEWEST_FIRST =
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

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;
    private final @NotNull View showing;
    /** Filers' names by the identifier the point stores them under. */
    private final @NotNull Map<String, String> resolvedActorNames;
    private final @NotNull ScreenText<WantedLevelHistoryMenuSettings> text;

    private WantedLevelHistoryMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull View showing,
            @NotNull Map<String, String> resolvedActorNames,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.showing = showing;
        this.resolvedActorNames = resolvedActorNames;
        this.text = new ScreenText<>(plugin.getWantedLevelHistoryMenuConfig(), Map.of("%player_name%", playerName));
    }

    /**
     * Looks up who filed the record's points, then opens the outstanding ones where {@code placement}
     * says.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull MenuNavigator.Placement placement
    ) {
        List<String> identifiers = Stream.concat(WantedChargeLedger.outstandingEntries(criminalRecord).stream(),
                        WantedChargeLedger.pastEntries(criminalRecord).stream())
                .map(WantedLevelHistoryEntryDto::actorIdentifier)
                .toList();
        MenuNavigator.show(plugin, viewer, placement, NameLookups.actors(plugin, identifiers),
                names -> Opening.screen(new WantedLevelHistoryMenu(plugin, viewer, criminalRecord, playerName,
                        View.OUTSTANDING, names, ListView.FIRST)));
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
    protected @NotNull List<? extends @Nullable MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        WantedLevelHistoryMenuSettings settings = text.settings();
        return Arrays.asList(
                trackButton(style),
                MenuDialogs.button(style, ButtonRole.SETTING,
                        text.text(showing == View.PAST ? settings.outstandingLabel() : settings.pastLabel()), null,
                        (player, _) -> MenuNavigator.replace(player, new WantedLevelHistoryMenu(plugin, player,
                                criminalRecord, playerName, showing.other(), resolvedActorNames, ListView.FIRST))));
    }

    /**
     * Opens the Track or Stop tracking confirmation, as the player file does. Left out for anyone who
     * is not an officer, and on an officer's own record.
     */
    private @Nullable MenuButton trackButton(@NotNull DialogStyle style) {
        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
        if (!trackable(viewer)) {
            return null;
        }
        boolean stops = PlayerActionConfirmMenu.trackKind(plugin, viewer, targetId) == PlayerActionConfirmMenu.Kind.STOP_TRACK;
        WantedLevelHistoryMenuSettings settings = text.settings();
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(stops ? settings.stopTrackLabel() : settings.trackLabel()),
                null, viewer, this::trackable, (player, _) -> track(player));
    }

    private boolean trackable(@NotNull Player player) {
        return HomelandSecurityPermission.OFFICER.has(player)
                && !player.getUniqueId().equals(criminalRecord.getOwnerUniqueIdentifier());
    }

    private void track(@NotNull Player player) {
        PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                PlayerActionConfirmMenu.trackKind(plugin, player, criminalRecord.getOwnerUniqueIdentifier()));
    }
}
