package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A player's jail events, jailed and released, newest first.
 * <p>
 * The officers behind every event are looked up when the screen opens, so turning a page asks for no
 * more names. An identifier that is not a UUID, such as {@code system:expiry}, is shown as it is.
 */
public class JailHistoryMenu extends ListScreen<JailHistoryDto> {

    private static final @NotNull Comparator<JailHistoryDto> NEWEST_FIRST =
            Comparator.comparingLong(JailHistoryDto::eventAtEpochMs).reversed();

    private final @NotNull JailHost plugin;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    /** Officers' names by the identifier the event stores them under. */
    private final @NotNull Map<String, String> resolvedActorNames;

    private final @NotNull ScreenText<JailHistoryMenuSettings> text;

    private JailHistoryMenu(
            @NotNull JailHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull Map<String, String> resolvedActorNames,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.resolvedActorNames = resolvedActorNames;
        this.text = new ScreenText<>(plugin.jailMenuConfigProvider().jailHistoryMenuConfig(),
                Map.of("%player_name%", playerName));
    }

    /**
     * Looks up the officers behind the record's events, then opens the newest page where
     * {@code placement} says.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull JailHost plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull MenuNavigator.Placement placement
    ) {
        MenuNavigator.show(plugin, viewer, placement,
                NameLookups.actors(plugin::profileService, plugin::homelandDatabase, actorsOf(criminalRecord.jailHistory())),
                names -> Opening.screen(new JailHistoryMenu(plugin, viewer, criminalRecord, playerName, names,
                        ListView.FIRST)));
    }

    /** The officers named by these events, for the lookup of their names. An event with no officer names nobody. */
    static @NotNull List<String> actorsOf(@NotNull Collection<JailHistoryDto> history) {
        return history.stream().map(JailHistoryDto::actorIdentifier).flatMap(Optional::stream).toList();
    }

    /** The officer an event is shown with: their name, or the missing-value text for an event no officer filed. */
    static @NotNull String actorText(@NotNull JailHistoryDto entry, @NotNull Map<String, String> resolvedActorNames,
                                     @NotNull String missing) {
        return entry.actorIdentifier()
                .map(actorIdentifier -> PlayerNames.displayActor(actorIdentifier, resolvedActorNames))
                .orElse(missing);
    }

    /**
     * Opens one jail event's screen on top of the current one, without the history under it. For a
     * screen that names a jailing, such as a debt the jailing levied. Looks up the officer first.
     */
    public static void openEntry(
            @NotNull Player viewer,
            @NotNull JailHost plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull JailHistoryDto entry
    ) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                NameLookups.actors(plugin::profileService, plugin::homelandDatabase, actorsOf(List.of(entry))), names -> {
                    JailHistoryMenu history = new JailHistoryMenu(plugin, viewer, criminalRecord, playerName,
                            names, ListView.FIRST);
                    return Opening.screen(new JailEntryMenu(plugin, viewer, criminalRecord, playerName, entry,
                            history.eventPlaceholders(entry)));
                });
    }

    @Override
    protected @NotNull Collection<JailHistoryDto> items() {
        return criminalRecord.jailHistory();
    }

    @Override
    protected @NotNull ListScreen<JailHistoryDto> at(@NotNull ListView view) {
        return new JailHistoryMenu(plugin, viewer, criminalRecord, playerName, resolvedActorNames, view);
    }

    @Override
    protected @NotNull ListQuery<JailHistoryDto> query(@NotNull ListView view) {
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
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noJailHistoryMessageMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull JailHistoryDto entry) {
        Map<String, String> values = eventPlaceholders(entry);
        return ListRow.button(text.text(text.settings().jailEventMiniMessage(), values), (player, _) ->
                MenuNavigator.open(player, new JailEntryMenu(plugin, player, criminalRecord, playerName, entry, values)));
    }

    /**
     * Back to the screen this was opened from. With nothing under it, the player's criminal record,
     * which is where this screen is opened from.
     */
    @Override
    protected @NotNull MenuButton exit(@NotNull DialogStyle style) {
        return MenuDialogs.backExit(style, viewer,
                () -> CriminalRecordMenu.create(viewer, plugin.recordHost(), criminalRecord, playerName));
    }

    /** Everything about one event that its row and its own screen can show. */
    private @NotNull Map<String, String> eventPlaceholders(@NotNull JailHistoryDto entry) {
        JailHistoryMenuSettings settings = text.settings();
        String missing = settings.missingValueText();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%event_type%", entry.eventType().id());
        placeholders.put("%date%", DisplayValues.dateTime(entry.eventAtEpochMs()));
        placeholders.put("%actor%", actorText(entry, resolvedActorNames, missing));
        placeholders.put("%reason%", entry.reason().orElse(missing));
        placeholders.put("%region%", entry.jailRegionIdentifier().orElse(missing));
        placeholders.put("%sentence%", entry.sentenceLengthMs().isPresent()
                ? DurationUtil.format(entry.sentenceLengthMs().getAsLong()) : missing);
        placeholders.put("%remaining%", remainingDisplay(entry));
        return placeholders;
    }

    /**
     * The time left on a jailing while it is the active sentence. Otherwise, and for a release, the
     * finished text.
     */
    private @NotNull String remainingDisplay(@NotNull JailHistoryDto entry) {
        JailHistoryMenuSettings settings = text.settings();
        if (entry.eventType() != JailHistoryDto.JailHistoryType.JAIL) {
            return settings.finishedText();
        }
        return plugin.findJailingManager().map(jailingManager -> {
            boolean isActiveRow = jailingManager.getActiveSentence(entry.criminalUniqueIdentifier())
                    .map(row -> entry.changeUuid().equals(row.changeUuid()))
                    .orElse(false);
            if (isActiveRow) {
                long remainingMs = jailingManager.getRemainingSentenceMs(entry.criminalUniqueIdentifier()).orElse(0L);
                if (remainingMs > 0) {
                    return DurationUtil.format(remainingMs);
                }
            }
            return settings.finishedText();
        }).orElse(settings.missingValueText());
    }
}
