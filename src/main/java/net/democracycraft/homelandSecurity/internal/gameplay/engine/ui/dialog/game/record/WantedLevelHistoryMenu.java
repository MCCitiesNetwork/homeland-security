package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedLevelHistoryMenuConfig;
import net.kyori.adventure.text.event.ClickCallback;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Menu that displays a paginated list of a player's wanted charges, newest first: the ones they still
 * answer for, or - in its other view - the ones they no longer do.
 * <p>
 * Opened only through {@link #open}: actor identifiers that are UUIDs are resolved to usernames
 * via the MojangService <em>before</em> the menu is built, so rendering is synchronous. Text
 * actors ({@code player:Steve}, {@code admin:console}, {@code system:case-solved}) are shown
 * as-is — every entry renders, whatever wrote it. Rows use the view's own configurable row format,
 * {@code history-entry-minimessage} or {@code past-entry-minimessage}. Pagination rebuilds the menu
 * through {@link #open}.
 */
@Dialog
public class WantedLevelHistoryMenu extends HomelandSecurityMenu<WantedLevelHistoryMenuConfig> {

    private static final int ITEMS_PER_PAGE = 5;

    /** Which of the player's charges the menu lists. */
    public enum View {
        /** What they are wanted for now: the charges the next sentence is added up from. */
        OUTSTANDING,
        /** What they no longer answer for: served, removed or cleared. */
        PAST;

        /** The view the switch button leads to. */
        @NotNull View other() {
            return this == OUTSTANDING ? PAST : OUTSTANDING;
        }
    }

    private final Player viewer;
    private final CriminalRecord criminalRecord;
    private final String playerName;
    private final List<WantedLevelHistoryEntryDto> history;
    private final Map<String, String> resolvedActorNames;
    private final int currentPage;
    private final HomelandSecurity plugin;
    private final Runnable backAction;
    private final View view;

    private WantedLevelHistoryMenu(
            @NotNull WantedLevelHistoryMenuConfig config,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull List<WantedLevelHistoryEntryDto> history,
            @NotNull Map<String, String> resolvedActorNames,
            int currentPage,
            @NotNull HomelandSecurity plugin,
            @NotNull Runnable backAction,
            @NotNull View view
    ) {
        super(config);
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.history = history;
        this.resolvedActorNames = resolvedActorNames;
        this.currentPage = currentPage;
        this.plugin = plugin;
        this.backAction = backAction;
        this.view = view;
    }

    /**
     * The charges a view lists, newest first.
     * <p>
     * The outstanding view answers what this player is wanted for now - the list the next sentence is
     * added up from - so every row there still costs time. The past view is what it leaves out: the
     * answer to "what was this player wanted for before". Which is which is the charge ledger's to
     * say, so a charge is on exactly one of them.
     */
    private static @NotNull List<WantedLevelHistoryEntryDto> entries(@NotNull CriminalRecord record, @NotNull View view) {
        List<WantedLevelHistoryEntryDto> charges = new ArrayList<>(view == View.OUTSTANDING
                ? WantedChargeLedger.outstandingEntries(record)
                : WantedChargeLedger.pastEntries(record));
        charges.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs).reversed());
        return charges;
    }

    /**
     * Opens with the default origin, the criminal record menu - the record flow's callers keep
     * this signature.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            int page
    ) {
        open(viewer, plugin, criminalRecord, playerName, View.OUTSTANDING, page,
                recordMenuBackAction(viewer, plugin, criminalRecord, playerName));
    }

    /**
     * Resolves the requested page's actor names asynchronously, then builds and shows the menu on
     * the main thread.
     * <p>
     * The back action is what makes this menu return to wherever it was opened from - the wanted
     * list, the criminal record - instead of one hard-coded screen. It threads through pagination
     * and the entry detail round-trip, so the whole navigation stack keeps one origin. It is also
     * the permission boundary: a viewer who reached this menu from the wanted list is never handed
     * the record menu they may not be allowed to open.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull View view,
            int page,
            @NotNull Runnable backAction
    ) {
        List<WantedLevelHistoryEntryDto> history = entries(criminalRecord, view);

        int totalPages = Math.max(1, (int) Math.ceil((double) history.size() / ITEMS_PER_PAGE));
        int clampedPage = Math.clamp(page, 0, totalPages - 1);

        Map<String, String> resolvedActorNames = new ConcurrentHashMap<>();
        List<CompletableFuture<Void>> nameLookups = new ArrayList<>();

        for (WantedLevelHistoryEntryDto entry : pageEntries(history, clampedPage)) {
            String actorIdentifier = entry.actorIdentifier();
            if (actorIdentifier == null || resolvedActorNames.containsKey(actorIdentifier)) {
                continue;
            }

            UUID actorUuid;
            try {
                actorUuid = UUID.fromString(actorIdentifier);
            } catch (IllegalArgumentException notAUuid) {
                continue; // text identifiers render as-is
            }

            nameLookups.add(plugin.getMojangService().getName(actorUuid)
                    .thenAccept(name -> {
                        if (name != null) {
                            resolvedActorNames.put(actorIdentifier, name);
                        }
                    })
                    .exceptionally(_ -> null)); // unresolved actors fall back to the local profile cache
        }

        CompletableFuture.allOf(nameLookups.toArray(new CompletableFuture<?>[0]))
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!viewer.isOnline()) {
                        return;
                    }

                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("%player_name%", playerName);
                    placeholders.put("%current_page%", String.valueOf(clampedPage + 1));
                    placeholders.put("%total_pages%", String.valueOf(totalPages));

                    WantedLevelHistoryMenuConfig config = new WantedLevelHistoryMenuConfig(
                            plugin.getWantedLevelHistoryMenuConfig(),
                            placeholders,
                            view == View.PAST
                    );

                    WantedLevelHistoryMenu menu = new WantedLevelHistoryMenu(
                            config, viewer, criminalRecord, playerName, history,
                            Map.copyOf(resolvedActorNames), clampedPage, plugin, backAction, view
                    );

                    io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
                    if (dialog != null) {
                        viewer.showDialog(dialog);
                    }
                }));
    }

    private static @NotNull List<WantedLevelHistoryEntryDto> pageEntries(@NotNull List<WantedLevelHistoryEntryDto> history, int page) {
        int start = page * ITEMS_PER_PAGE;
        if (start >= history.size()) {
            return List.of();
        }
        return history.subList(start, Math.min(start + ITEMS_PER_PAGE, history.size()));
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) history.size() / ITEMS_PER_PAGE));
    }


    @DialogBody(id = "page_info", order = 2)
    public PlainMessageDialogBody getPageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getPageInfo(), config.getPageInfoWidth()
        );
    }

    @DialogButton(id = "history_entries", order = 1)
    public List<ActionButton> getHistoryEntryButtons() {
        List<WantedLevelHistoryEntryDto> entries = pageEntries(history, currentPage);

        if (entries.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoHistoryMessage())
                            .width(config.getHistoryEntryWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (WantedLevelHistoryEntryDto entry : entries) {
            WantedEntryPlaceholders text = WantedEntryPlaceholders.of(
                    plugin, criminalRecord, playerName, entry, resolvedActorNames);

            // Rows are a button list, so each one carries its own built action: clicking opens the
            // detail view of that change, with all its data pre-bound as config placeholders.
            buttons.add(ActionButton.builder(config.getHistoryEntry(text.placeholders(), text.fragments()))
                    .width(config.getHistoryEntryWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (!(audience instanceof Player clicking)) return;
                        openEntryDetail(clicking, entry, text);
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
    }

    private void openEntryDetail(
            @NotNull Player viewer,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull WantedEntryPlaceholders text
    ) {
        WantedEntryMenuConfig entryConfig = new WantedEntryMenuConfig(
                plugin.getWantedEntryMenuConfig(), text.placeholders(), text.fragments());

        Runnable returnToList = () -> open(viewer, plugin, criminalRecord, playerName, view, currentPage, backAction);
        WantedEntryMenu entryMenu = new WantedEntryMenu(entryConfig, plugin, criminalRecord, playerName, returnToList, entry, viewer);
        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(entryMenu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    @DialogButton(id = "previous_page", order = 2)
    public ActionButton.Builder getPreviousPageButton() {
        if (currentPage <= 0) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        open(player, plugin, criminalRecord, playerName, view, currentPage - 1, backAction);
    }

    @DialogButton(id = "next_page", order = 3)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= getTotalPages() - 1) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        open(player, plugin, criminalRecord, playerName, view, currentPage + 1, backAction);
    }

    /**
     * Switches between the charges the player still answers for and the ones they no longer do.
     * Named for the view it leads to. Anyone who can open one view can open the other: both are read
     * from the same record.
     */
    @DialogButton(id = "switch_view", order = 4)
    public @NotNull ActionButton.Builder getSwitchViewButton() {
        return ActionButton.builder(config.getSwitchButton())
                .width(config.getSwitchButtonWidth());
    }

    @DialogButtonHandler(buttonId = "switch_view")
    public void handleSwitchView(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        open(player, plugin, criminalRecord, playerName, view.other(), 0, backAction);
    }

    /**
     * The tracking button, an officer-only action: for everyone else it simply does not exist - the
     * return-null-to-hide contract from CLAUDE.md, since the action does not apply to them at all.
     * <p>
     * Gone from an officer's own record for the same reason: there is nothing to follow to, and a
     * button whose whole promise is finding somebody reads as broken when the somebody is you.
     * <p>
     * It says which of the two things it does. A track is something an officer started and can call
     * off, not a setting that stays how it was left, so while this is the player they are following
     * the button reads as a cancel rather than repeating the word that started it.
     */
    @DialogButton(id = "track_player", order = 5)
    public @Nullable ActionButton.Builder getTrackPlayerButton() {
        if (!HomelandSecurityPermission.OFFICER.has(viewer)) {
            return null; // returning null hides the button
        }
        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
        if (viewer.getUniqueId().equals(targetId)) {
            return null; // your own record: there is nowhere to be pointed
        }

        boolean cancels = targetId.equals(
                plugin.getPlayerTrackingManager().getTrackedTarget(viewer.getUniqueId()));

        return ActionButton.builder(cancels ? config.getCancelTrackButton() : config.getTrackButton())
                .width(config.getTrackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "track_player")
    public void handleTrackPlayer(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // Re-checked on click: the button was built when the dialog was, and the click arrives
        // from the client - never trust it to have come from a button that was rendered.
        if (!HomelandSecurityPermission.OFFICER.has(player)) return;

        UUID targetId = criminalRecord.getOwnerUniqueIdentifier();
        if (player.getUniqueId().equals(targetId)) return;

        // Every outcome speaks in chat, and the dialog covers it.
        player.closeDialog();
        var tracking = plugin.getPlayerTrackingManager();

        // Same button, both directions - and it said which one it was when it was drawn. Re-read
        // here because the track may have ended, or moved to somebody else, since then.
        if (targetId.equals(tracking.getTrackedTarget(player.getUniqueId()))) {
            tracking.stopTracking(player.getUniqueId());
            Messages.send(player, MessageKeys.TRACKING_STOPPED);
            return;
        }

        Player target = plugin.getServer().getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            Messages.send(player, MessageKeys.TRACKING_TARGET_OFFLINE, Messages.value("player", playerName));
            return;
        }

        tracking.startTracking(player, targetId, playerName);
        Messages.send(player, MessageKeys.TRACKING_STARTED, Messages.value("player", playerName));
    }

    @DialogButton(id = "back", order = 6)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player)) return;
        backAction.run();
    }

    /**
     * The record-flow origin: back rebuilds the criminal record menu. Only handed out by the
     * default {@code open} overload, which the record flow calls - a wanted-list viewer never
     * gets this action, and with it never a record menu their permissions may not cover.
     */
    private static @NotNull Runnable recordMenuBackAction(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName
    ) {
        return () -> {
            if (!viewer.isOnline()) {
                return;
            }

            Map<String, String> placeholders = CriminalRecordPlaceholders.of(criminalRecord, playerName, plugin);

            CriminalRecordMenuConfig recordConfig = new CriminalRecordMenuConfig(
                    HomelandSecurityApi.getInstance().getCriminalRecordMenuConfig(), placeholders);

            CriminalRecordMenu recordMenu = new CriminalRecordMenu(criminalRecord, recordConfig, playerName, plugin);
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(recordMenu);
            if (dialog != null) {
                viewer.showDialog(dialog);
            }
        };
    }

    public @NotNull CriminalRecord getCriminalRecord() { return criminalRecord; }
    public @NotNull String getPlayerName() { return playerName; }
}
