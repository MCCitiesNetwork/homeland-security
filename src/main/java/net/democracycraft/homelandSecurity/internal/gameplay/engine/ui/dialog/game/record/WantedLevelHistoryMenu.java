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
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedLevelHistoryMenuConfig;
import net.kyori.adventure.text.event.ClickCallback;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Menu that displays a paginated list of wanted level history entries, newest first.
 * <p>
 * Opened only through {@link #open}: actor identifiers that are UUIDs are resolved to usernames
 * via the MojangService <em>before</em> the menu is built, so rendering is synchronous. Text
 * actors ({@code player:Steve}, {@code admin:console}, {@code system:case-solved}) are shown
 * as-is — every entry renders, whatever wrote it. Rows use the configurable
 * {@code history-entry-minimessage} format. Pagination rebuilds the menu through {@link #open}.
 */
@Dialog
public class WantedLevelHistoryMenu extends HomelandSecurityMenu<WantedLevelHistoryMenuConfig> {

    private static final int ITEMS_PER_PAGE = 5;
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm");

    private final CriminalRecord criminalRecord;
    private final String playerName;
    private final List<WantedLevelHistoryEntryDto> history;
    private final Map<String, String> resolvedActorNames;
    private final int currentPage;
    private final HomelandSecurity plugin;
    private final Runnable backAction;

    private WantedLevelHistoryMenu(
            @NotNull WantedLevelHistoryMenuConfig config,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName,
            @NotNull List<WantedLevelHistoryEntryDto> history,
            @NotNull Map<String, String> resolvedActorNames,
            int currentPage,
            @NotNull HomelandSecurity plugin,
            @NotNull Runnable backAction
    ) {
        super(config);
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.history = history;
        this.resolvedActorNames = resolvedActorNames;
        this.currentPage = currentPage;
        this.plugin = plugin;
        this.backAction = backAction;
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
        open(viewer, plugin, criminalRecord, playerName, page,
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
            int page,
            @NotNull Runnable backAction
    ) {
        List<WantedLevelHistoryEntryDto> history = new ArrayList<>(criminalRecord.getWantedLevelHistory());
        history.sort(Comparator.comparingLong(WantedLevelHistoryEntryDto::changedAtEpochMs).reversed());

        int totalPages = Math.max(1, (int) Math.ceil((double) history.size() / ITEMS_PER_PAGE));
        int clampedPage = Math.clamp(page, 0, totalPages - 1);

        Map<String, String> resolvedActorNames = new java.util.concurrent.ConcurrentHashMap<>();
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
                    .exceptionally(_ -> null)); // unresolved actors fall back to the raw identifier
        }

        CompletableFuture.allOf(nameLookups.toArray(new CompletableFuture[0]))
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
                            placeholders
                    );

                    WantedLevelHistoryMenu menu = new WantedLevelHistoryMenu(
                            config, criminalRecord, playerName, history,
                            Map.copyOf(resolvedActorNames), clampedPage, plugin, backAction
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

    @DialogBody(id = "player_name", order = 1)
    public PlainMessageDialogBody getPlayerNameBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getPlayerName(), config.getPlayerNameWidth()
        );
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
            Map<String, String> entryPlaceholders = new HashMap<>();
            entryPlaceholders.put("%player_name%", playerName);
            entryPlaceholders.put("%wanted_level%", String.valueOf(entry.newWantedLevel()));
            entryPlaceholders.put("%previous_wanted_level%", String.valueOf(entry.previousWantedLevel()));
            entryPlaceholders.put("%date%", DATE_FORMAT.format(new Date(entry.changedAtEpochMs())));
            entryPlaceholders.put("%officer%", displayActor(entry.actorIdentifier()));
            entryPlaceholders.put("%reason%", entry.reason() != null ? entry.reason() : "N/A");
            entryPlaceholders.put("%investigation%", displayInvestigation(entry.investigationUniqueIdentifier()));
            // Printed as stored: the note carries its own label, so the screen does not need to know
            // what a given kind of entry chose to record there.
            entryPlaceholders.put("%metadata%", entry.metadata() != null && !entry.metadata().isBlank()
                    ? entry.metadata()
                    : "N/A");

            // Rows are a button list, so each one carries its own built action: clicking opens the
            // detail view of that change, with all its data pre-bound as config placeholders.
            buttons.add(ActionButton.builder(config.getHistoryEntry(entryPlaceholders))
                    .width(config.getHistoryEntryWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (!(audience instanceof Player clicking)) return;
                        openEntryDetail(clicking, entryPlaceholders);
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
    }

    private void openEntryDetail(@NotNull Player viewer, @NotNull Map<String, String> entryPlaceholders) {
        WantedEntryMenuConfig entryConfig = new WantedEntryMenuConfig(
                plugin.getWantedEntryMenuConfig(),
                entryPlaceholders
        );

        WantedEntryMenu entryMenu = new WantedEntryMenu(entryConfig, plugin, criminalRecord, playerName, currentPage, backAction);
        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(entryMenu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    /**
     * Shows the linked investigation by title when it is still loaded, by identifier otherwise.
     */
    private @NotNull String displayInvestigation(java.util.UUID investigationId) {
        if (investigationId == null) {
            return "N/A";
        }
        try {
            var investigation = plugin.getInvestigationManager().getInvestigation(investigationId);
            if (investigation != null) {
                return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(investigation.getTitle());
            }
        } catch (IllegalStateException notReady) {
            // fall through to the identifier
        }
        return investigationId.toString();
    }

    private @NotNull String displayActor(String actorIdentifier) {
        if (actorIdentifier == null) {
            return "N/A";
        }
        return resolvedActorNames.getOrDefault(actorIdentifier, actorIdentifier);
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
        open(player, plugin, criminalRecord, playerName, currentPage - 1, backAction);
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
        open(player, plugin, criminalRecord, playerName, currentPage + 1, backAction);
    }

    @DialogButton(id = "back", order = 4)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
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

            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("%player_name%", playerName);
            placeholders.put("%created_at%", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(criminalRecord.getCreatedAtEpochMs())));
            placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
            placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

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
