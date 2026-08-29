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
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every player currently carrying a wanted level, highest first, one row each.
 * <p>
 * Opened only through {@link #open}: the wanted set comes from the database and the names come from
 * the Mojang service, so both are resolved before the menu exists and rendering stays synchronous —
 * no future is ever blocked on from the main thread. A name that cannot be resolved falls back to
 * the UUID rather than dropping the row, because a wanted player nobody can see is worse than one
 * shown by identifier.
 * <p>
 * Clicking a row opens that player's wanted history, the same screen their criminal record links to.
 */
@Dialog
public class WantedListMenu extends HomelandSecurityMenu<WantedListMenuConfig> {

    private static final int ITEMS_PER_PAGE = 5;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull List<CriminalRecord> wanted;
    private final @NotNull Map<UUID, String> names;
    private final int currentPage;

    private WantedListMenu(
            @NotNull WantedListMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull List<CriminalRecord> wanted,
            @NotNull Map<UUID, String> names,
            int currentPage
    ) {
        super(config);
        this.plugin = plugin;
        this.wanted = wanted;
        this.names = names;
        this.currentPage = currentPage;
    }

    /**
     * Loads the wanted players and the names for the requested page, then builds and shows the menu
     * on the main thread.
     *
     * @param viewer the officer or detective looking at the list
     * @param plugin the plugin
     * @param page   the page to open, clamped to what exists
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, int page) {
        plugin.getPlayerRecordManager().findWantedCriminalRecords()
                .thenCompose(wanted -> resolveNames(plugin, wanted, page)
                        .thenAccept(names -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (!viewer.isOnline()) {
                                return;
                            }
                            show(viewer, plugin, wanted, names, page);
                        })))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> viewer.sendMessage(
                            Component.text("Could not load the wanted list: " + throwable.getMessage(),
                                    NamedTextColor.RED)));
                    return null;
                });
    }

    /**
     * Resolves the names of the players shown on one page only: the list can be long, and a name
     * lookup per wanted player would make opening it cost a round trip each.
     */
    private static @NotNull CompletableFuture<Map<UUID, String>> resolveNames(
            @NotNull HomelandSecurity plugin,
            @NotNull List<CriminalRecord> wanted,
            int page
    ) {
        Map<UUID, String> names = new ConcurrentHashMap<>();
        List<CompletableFuture<Void>> lookups = new ArrayList<>();

        for (CriminalRecord record : pageOf(wanted, clampPage(page, wanted.size()))) {
            UUID playerId = record.getOwnerUniqueIdentifier();

            Player online = plugin.getServer().getPlayer(playerId);
            if (online != null) {
                names.put(playerId, online.getName());
                continue;
            }

            lookups.add(plugin.getMojangService().getName(playerId)
                    .thenAccept(name -> {
                        if (name != null) {
                            names.put(playerId, name);
                        }
                    })
                    .exceptionally(ex -> null)); // unresolved names fall back to the identifier
        }

        return CompletableFuture.allOf(lookups.toArray(new CompletableFuture[0]))
                .thenApply(ignored -> Map.copyOf(names));
    }

    private static void show(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull List<CriminalRecord> wanted,
            @NotNull Map<UUID, String> names,
            int page
    ) {
        int clampedPage = clampPage(page, wanted.size());

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%wanted_count%", String.valueOf(wanted.size()));
        placeholders.put("%current_page%", String.valueOf(clampedPage + 1));
        placeholders.put("%total_pages%", String.valueOf(totalPages(wanted.size())));

        WantedListMenuConfig config = new WantedListMenuConfig(
                plugin.getWantedListMenuConfig(), placeholders);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(
                new WantedListMenu(config, plugin, wanted, names, clampedPage));

        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    private static int totalPages(int size) {
        return Math.max(1, (int) Math.ceil((double) size / ITEMS_PER_PAGE));
    }

    private static int clampPage(int page, int size) {
        return Math.max(0, Math.min(page, totalPages(size) - 1));
    }

    private static @NotNull List<CriminalRecord> pageOf(@NotNull List<CriminalRecord> wanted, int page) {
        int start = page * ITEMS_PER_PAGE;
        if (start >= wanted.size()) {
            return List.of();
        }
        return wanted.subList(start, Math.min(start + ITEMS_PER_PAGE, wanted.size()));
    }

    @DialogBody(id = "page_info", order = 1)
    public PlainMessageDialogBody getPageInfo() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getPageInfo(), config.getPageInfoWidth());
    }

    @DialogButton(id = "wanted_entries", order = 1)
    public List<ActionButton> getWantedButtons() {
        List<CriminalRecord> entries = pageOf(wanted, currentPage);

        if (entries.isEmpty()) {
            return List.of(ActionButton.builder(config.getNoWanted())
                    .width(config.getWantedEntryWidth())
                    .build());
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (CriminalRecord record : entries) {
            UUID playerId = record.getOwnerUniqueIdentifier();
            String playerName = names.getOrDefault(playerId, playerId.toString());

            // A row per player, so each button carries its own built action: the clicked record is
            // captured here because nothing else distinguishes one row from another.
            buttons.add(ActionButton.builder(config.getWantedEntry(Map.of(
                            "%player_name%", playerName,
                            "%wanted_level%", String.valueOf(record.getWantedLevel()))))
                    .width(config.getWantedEntryWidth())
                    .action(DialogAction.customClick((response, audience) -> {
                        if (!(audience instanceof Player clicking)) return;
                        // Back from the history returns to this list, on this page - never to the
                        // record menu, which needs its own permission this viewer may not hold.
                        int listPage = currentPage;
                        WantedLevelHistoryMenu.open(clicking, plugin, record, playerName, 0,
                                () -> WantedListMenu.open(clicking, plugin, listPage));
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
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
        open(player, plugin, currentPage - 1);
    }

    @DialogButton(id = "next_page", order = 3)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= totalPages(wanted.size()) - 1) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        open(player, plugin, currentPage + 1);
    }
}
