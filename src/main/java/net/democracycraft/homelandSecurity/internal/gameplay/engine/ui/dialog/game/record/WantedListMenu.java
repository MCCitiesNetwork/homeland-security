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
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
 * Clicking a row starts tracking that player, or cancels the track when it is already them: this
 * screen is the hunt board, so the action it offers is the hunt. Their wanted history stays where it
 * always was, on their criminal record.
 * <p>
 * Hovering a row lists what they are still wanted for - the charges filed since their last jailing -
 * so an officer picks a target by what they did rather than by a number.
 */
@Dialog
public class WantedListMenu extends HomelandSecurityMenu<WantedListMenuConfig>
        implements NavigableMenu {

    private static final int ITEMS_PER_PAGE = 5;

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull WantedGroup group;
    private final @NotNull List<CriminalRecord> wanted;
    private final @NotNull Map<UUID, String> names;
    private final int currentPage;

    /**
     * Who is looking. Needed to build the rows: whether a row's click tracks or cancels depends on
     * who this list belongs to, and a tooltip is baked into the dialog at build time.
     */
    private final @NotNull UUID viewerId;

    private WantedListMenu(
            @NotNull WantedListMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull WantedGroup group,
            @NotNull List<CriminalRecord> wanted,
            @NotNull Map<UUID, String> names,
            int currentPage,
            @NotNull UUID viewerId
    ) {
        super(config);
        this.plugin = plugin;
        this.group = group;
        this.wanted = wanted;
        this.names = names;
        this.currentPage = currentPage;
        this.viewerId = viewerId;
    }

    /**
     * Loads the wanted players and the names for the requested page, then builds and shows the menu
     * on the main thread.
     *
     * @param viewer the officer or detective looking at the list
     * @param plugin the plugin
     * @param page   the page to open, clamped to what exists
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull WantedGroup group,
            int page) {
        plugin.getPlayerRecordManager().findWantedCriminalRecords()
                .thenApply(all -> all.stream().filter(record -> group.contains(plugin, record)).toList())
                .thenCompose(wanted -> resolveNames(plugin, wanted, page)
                        .thenAccept(names -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (!viewer.isOnline()) {
                                return;
                            }
                            show(viewer, plugin, group, wanted, names, page);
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
                    .exceptionally(ex -> null)); // unresolved names fall back to the local profile cache
        }

        return CompletableFuture.allOf(lookups.toArray(new CompletableFuture[0]))
                .thenApply(ignored -> Map.copyOf(names));
    }

    private static void show(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull WantedGroup group,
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

        Map<String, String> count = Map.of("%count%", String.valueOf(wanted.size()));
        config = config.titled(switch (group) {
            case ONLINE -> config.getOnlineTitle(count);
            case OFFLINE -> config.getOfflineTitle(count);
            case ALL -> config.getAllTitle(count);
        });

        // Pushed onto the trail rather than shown outright, so Back returns to the hub.
        MenuNavigator.open(viewer, new WantedListMenu(config, plugin, group, wanted, names, clampedPage, viewer.getUniqueId()));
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

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WantedListMenu(config, plugin, group, wanted, names, currentPage, viewerId);
    }

    @DialogButton(id = "back", order = 9)
    public @NotNull ActionButton.Builder backButton() {
        return ActionButton.builder(config.getBackButton()).width(config.getCloseButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        MenuNavigator.back(player);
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
            String playerName = PlayerNames.displayName(playerId, names.get(playerId));

            Map<String, String> rowPlaceholders = Map.of(
                    "%player_name%", playerName,
                    "%wanted_level%", String.valueOf(record.getWantedLevel()));

            // A row per player, so each button carries its own built action: the clicked record is
            // captured here because nothing else distinguishes one row from another.
            buttons.add(ActionButton.builder(config.getWantedEntry(rowPlaceholders))
                    .width(config.getWantedEntryWidth())
                    .tooltip(config.getChargesTooltip(
                            rowPlaceholders,
                            WantedChargeLedger.outstandingReasons(record),
                            clickHint(playerId, rowPlaceholders)))
                    .action(DialogAction.customClick((response, audience) -> {
                        if (!(audience instanceof Player clicking)) return;
                        trackFromRow(clicking, playerId, playerName);
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
    }

    /**
     * The closing line of a row's tooltip, which is the promise the click has to keep: cancel when
     * this is who the viewer is already following, offline when there is nothing to point at,
     * otherwise track.
     * <p>
     * No line at all for a viewer who cannot track, and for their own row. The list is readable on
     * {@code wanted.view} alone, so a detective may be looking at rows whose click does nothing;
     * the tooltip then just says what the player is wanted for and promises nothing.
     */
    private @Nullable Component clickHint(@NotNull UUID targetId, @NotNull Map<String, String> rowPlaceholders) {
        Player viewer = plugin.getServer().getPlayer(viewerId);
        if (viewer == null || !HomelandSecurityPermission.OFFICER.has(viewer)) {
            return null;
        }
        if (viewerId.equals(targetId)) {
            return null; // your own row: there is nowhere to be pointed
        }

        var tracking = plugin.getPlayerTrackingManager();

        if (targetId.equals(tracking.getTrackedTarget(viewerId))) {
            return config.getCancelTrackHint(rowPlaceholders);
        }

        Player target = plugin.getServer().getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            return config.getOfflineHint(rowPlaceholders);
        }

        return config.getTrackHint(rowPlaceholders);
    }

    /**
     * Starts the track the clicked row promised, or cancels it when it was already running against
     * this player.
     * <p>
     * Every condition the tooltip was built from is checked again here. The row was rendered when
     * the dialog was, the target may have logged off since, and the click arrives from the client -
     * never trust it to have come from a button that was actually shown.
     */
    private void trackFromRow(@NotNull Player clicking, @NotNull UUID targetId, @NotNull String playerName) {
        if (!HomelandSecurityPermission.OFFICER.has(clicking)) {
            return; // no compass to hand out; the row is the list's content, not their action
        }

        // Every outcome speaks in chat, and the dialog covers it.
        clicking.closeDialog();

        if (clicking.getUniqueId().equals(targetId)) {
            return; // your own row: there is nowhere to be pointed
        }

        var tracking = plugin.getPlayerTrackingManager();

        // Clicking whoever you are already following calls the hunt off - the same cancel the
        // command and the history screen offer, reached from the board you started it on.
        if (targetId.equals(tracking.getTrackedTarget(clicking.getUniqueId()))) {
            tracking.stopTracking(clicking.getUniqueId());
            Messages.send(clicking, MessageKeys.TRACKING_STOPPED);
            return;
        }

        Player target = plugin.getServer().getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            Messages.send(clicking, MessageKeys.TRACKING_TARGET_OFFLINE, Messages.value("player", playerName));
            return;
        }

        tracking.startTracking(clicking, targetId, playerName);
        Messages.send(clicking, MessageKeys.TRACKING_STARTED, Messages.value("player", playerName));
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
        open(player, plugin, group, currentPage - 1);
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
        open(player, plugin, group, currentPage + 1);
    }
}
