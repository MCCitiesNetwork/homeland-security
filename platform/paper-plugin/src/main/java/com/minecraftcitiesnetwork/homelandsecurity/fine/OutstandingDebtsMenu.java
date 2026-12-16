package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListOption;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Every outstanding debt, for staff. It can be narrowed to a player's name and one government, and
 * sorted by largest, oldest, or a payment in progress. Each row opens {@link DebtDetailMenu}.
 * <p>
 * The debts are read from {@link FineDebts} when the list opens and carried across page turns and
 * Apply, filtered in memory. They are read again whenever the list is shown again - on Back, or after
 * a row turns out to be gone - so a debt paid or forgiven since leaves the list, its count and its
 * total. The governments' names are looked up when the list opens. The debtors'
 * names are looked up, off the main thread, for the page being shown, and kept across pages. The
 * first find looks up every debtor's name before it is matched, so typing never reads a player file
 * on the main thread.
 */
public class OutstandingDebtsMenu extends ListScreen<FineDebt> {

    /** Who may see other players' debts: this list, each debt's screen, a player file's Debts and {@code /hs debts}. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.DEBT_OTHERS;

    private static final @NotNull String GOVERNMENT = "government";
    private static final @NotNull String SORT = "sort";

    /** The government choice that keeps every government. Another choice's id has a prefix, so none can clash with it. */
    private static final @NotNull String ALL_GOVERNMENTS = "all";
    private static final @NotNull String GOVERNMENT_PREFIX = "g:";

    /** What a government nobody could name is kept as, so it is not asked for again. Shown as the unnamed text. */
    private static final @NotNull String NO_NAME = "";

    private final @NotNull FineHost plugin;
    private final @NotNull FineDebts debts;

    /**
     * The debtors' and the governments' names found so far, a miss kept as the unknown name or as
     * {@link #NO_NAME}. Shared by every view of the list, and only ever added to.
     */
    private final @NotNull Map<UUID, String> debtorNames;
    private final @NotNull Map<String, String> governmentNames;
    private final @NotNull OutstandingDebtsMenuConfig text;

    /** The debts as they were when the list opened. */
    private final @NotNull List<FineDebt> all;

    /** What each debtor is called on this screen, worked out the first time it is asked. */
    private final @NotNull Map<UUID, String> displayNames;

    private @Nullable OutstandingDebtsQuery.Overview overview;
    private @Nullable List<ListOption> options;

    private OutstandingDebtsMenu(
            @NotNull FineHost plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull List<FineDebt> all,
            @NotNull Map<UUID, String> debtorNames,
            @NotNull Map<UUID, String> displayNames,
            @NotNull Map<String, String> governmentNames,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.debts = debts;
        this.all = all;
        this.debtorNames = debtorNames;
        this.displayNames = displayNames;
        this.governmentNames = governmentNames;
        this.text = new OutstandingDebtsMenuConfig(plugin.outstandingDebtsMenuConfig());
    }

    /** The list with the overview it has already worked out. */
    private OutstandingDebtsMenu(
            @NotNull FineHost plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull List<FineDebt> all,
            @NotNull Map<UUID, String> debtorNames,
            @NotNull Map<UUID, String> displayNames,
            @NotNull Map<String, String> governmentNames,
            @NotNull OutstandingDebtsQuery.Overview overview,
            @NotNull ListView view
    ) {
        this(plugin, viewer, debts, all, debtorNames, displayNames, governmentNames, view);
        this.overview = overview;
    }

    /**
     * Looks up the governments' names and the names on the first page, then opens the list where
     * {@code placement} says: the root for {@code /hs debts}, on top for Home. Until the debts have
     * loaded, the screen asked from says the system is not ready. Main thread.
     */
    public static void open(@NotNull Player viewer, @NotNull FineHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        Optional<FineDebts> debtsFound = plugin.findFineDebts();
        if (debtsFound.isEmpty()) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        FineDebts debts = debtsFound.orElseThrow();
        OutstandingDebtsMenu first = first(plugin, viewer, debts);
        MenuNavigator.show(plugin, viewer, placement, first.named(first.unresolved(), first.unnamedGovernments()));
    }

    /**
     * This screen, once {@code debtors} and {@code governments} are looked up and kept, a miss as well,
     * so a name nobody has is not asked for again on every Back. Main thread.
     */
    private @NotNull Pending<?> named(@NotNull Set<UUID> debtors, @NotNull Set<String> governments) {
        CompletableFuture<NameLookups.Found<UUID>> people = NameLookups.lookUpPlayers(plugin::accountLookups, plugin::homelandDatabase, debtors);
        CompletableFuture<NameLookups.Found<String>> owedTo = NameLookups.lookUp(plugin::homelandDatabase, governments,
                plugin.fineCollectionService()::displayName);
        return new Pending<>(people.thenCombine(owedTo, Map::entry), found -> {
            learn(found.getKey().keptAs(PlayerNames.unknownName()));
            governmentNames.putAll(found.getValue().keptAs(NO_NAME));
            return Opening.screen(this);
        });
    }

    /** The list at its first page, with no names known yet. */
    static @NotNull OutstandingDebtsMenu first(@NotNull FineHost plugin, @NotNull Player viewer,
                                               @NotNull FineDebts debts) {
        return new OutstandingDebtsMenu(plugin, viewer, debts, List.copyOf(debts.allOutstandingDebts()),
                new HashMap<>(), new HashMap<>(), new HashMap<>(), ListView.FIRST);
    }

    // ------------------------------------------------------------------ what the list holds

    @Override
    protected @NotNull Collection<FineDebt> items() {
        return all;
    }

    private @NotNull OutstandingDebtsQuery.Overview overview() {
        if (overview == null) {
            overview = OutstandingDebtsQuery.overview(all, view.find(), this::debtorName);
        }
        return overview;
    }

    /** The same names and debts at another view. What the find matched carries over while the find does. */
    @Override
    protected @NotNull ListScreen<FineDebt> at(@NotNull ListView view) {
        if (overview != null && view.find().equals(this.view.find())) {
            return new OutstandingDebtsMenu(plugin, viewer, debts, all, debtorNames, displayNames, governmentNames,
                    overview, view);
        }
        return new OutstandingDebtsMenu(plugin, viewer, debts, all, debtorNames, displayNames, governmentNames, view);
    }

    /**
     * The debts read again, at the same view, with the names found so far. A debtor or a government new
     * to the list is named by {@link #reload}.
     */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new OutstandingDebtsMenu(plugin, viewer, debts, List.copyOf(debts.allOutstandingDebts()), debtorNames,
                displayNames, governmentNames, view);
    }

    /**
     * Looks up the names of debtors and governments new to the list before it is shown again, when
     * there are any.
     */
    @Override
    public @NotNull Optional<Reload> reload(@NotNull Player player) {
        Set<UUID> unresolved = unresolved();
        Set<String> unnamed = unnamedGovernments();
        if (unresolved.isEmpty() && unnamed.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Reload.of(plugin, player, named(unresolved, unnamed)));
    }

    /**
     * Adds debtors' names that have just been found, and replaces the fallback any of them had. The
     * page and the overview this view has worked out stay: names change neither. Main thread.
     */
    private void learn(@NotNull Map<UUID, String> found) {
        debtorNames.putAll(found);
        displayNames.keySet().removeAll(found.keySet());
    }

    @Override
    protected @NotNull ListQuery<FineDebt> query(@NotNull ListView view) {
        return keptGovernment(view)
                .map(government -> OutstandingDebtsQuery.of(view.find(), government, sortOf(view), view.page()))
                .orElseGet(() -> OutstandingDebtsQuery.of(view.find(), sortOf(view), view.page()));
    }

    /** The government the view keeps; empty for all of them. */
    private @NotNull Optional<String> keptGovernment(@NotNull ListView view) {
        String chosen = view.choice(GOVERNMENT);
        return chosen.startsWith(GOVERNMENT_PREFIX)
                ? overview().kept(chosen.substring(GOVERNMENT_PREFIX.length())) : Optional.empty();
    }

    private @NotNull OutstandingDebtsQuery.Sort sortOf(@NotNull ListView view) {
        String chosen = view.choice(SORT);
        return OutstandingDebtsQuery.Sort.fromId(chosen).orElse(OutstandingDebtsQuery.Sort.LARGEST);
    }

    // ------------------------------------------------------------------ names

    private @NotNull String debtorName(@NotNull UUID debtor) {
        return displayNames.computeIfAbsent(debtor, id -> PlayerNames.displayName(id, debtorNames));
    }

    private @NotNull String governmentName(@NotNull String government) {
        String name = governmentNames.get(government);
        return name != null && !name.isEmpty() ? name : text.unnamedGovernmentText();
    }

    /** The governments a debt is owed to that have not been looked up yet. */
    private @NotNull Set<String> unnamedGovernments() {
        Set<String> unnamed = new LinkedHashSet<>();
        for (FineDebt debt : all) {
            if (!governmentNames.containsKey(debt.government())) {
                unnamed.add(debt.government());
            }
        }
        return unnamed;
    }

    /**
     * The debtors whose names must be known before this view is shown: every debtor while something is
     * typed in the find, since the find reads them all, and otherwise those on the page. Without a find
     * the page is worked out here and is the one shown.
     */
    private @NotNull Set<UUID> unresolved() {
        Collection<FineDebt> needed = view.find().isBlank() ? shown().items() : all;
        Set<UUID> unresolved = new LinkedHashSet<>();
        for (FineDebt debt : needed) {
            if (!debtorNames.containsKey(debt.debtor())) {
                unresolved.add(debt.debtor());
            }
        }
        return unresolved;
    }

    /** Looks up the names the view being turned to needs before showing it, and keeps them. */
    @Override
    protected void showAt(@NotNull Player player, @NotNull ListScreen<FineDebt> next) {
        OutstandingDebtsMenu menu = (OutstandingDebtsMenu) next;
        replaceAfterLookup(plugin, player, menu, menu.unresolved(), menu::learn);
    }

    // ------------------------------------------------------------------ what the screen says

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noneMiniMessage());
    }

    @Override
    protected @NotNull Component noMatchesLine() {
        return text.text(text.settings().noMatchesMiniMessage());
    }

    @Override
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<FineDebt> page) {
        return Optional.of(text.text(text.settings().countMiniMessage(), Map.of(
                "%matches%", String.valueOf(page.matches()),
                "%total%", String.valueOf(page.total()),
                "%owed%", Cents.format(plugin.payoutService(), keptGovernment(view).map(overview()::owed).orElseGet(overview()::owedAll)))));
    }

    @Override
    protected @NotNull Optional<Component> findLabel() {
        return Optional.of(text.text(text.settings().findInputLabel()));
    }

    @Override
    protected @NotNull String searchText(@NotNull FineDebt debt) {
        return debtorName(debt.debtor());
    }

    @Override
    protected @NotNull List<ListOption> options() {
        if (options == null) {
            options = List.of(governmentOption(), sortOption());
        }
        return options;
    }

    /** All, then every government a debt is owed to, by name. */
    private @NotNull ListOption governmentOption() {
        List<ListOption.Choice> choices = new ArrayList<>();
        choices.add(new ListOption.Choice(ALL_GOVERNMENTS, text.text(text.settings().allGovernmentsLabel())));
        overview().governments().stream()
                .sorted(Comparator.comparing(this::governmentName).thenComparing(Comparator.naturalOrder()))
                .forEach(id -> choices.add(new ListOption.Choice(GOVERNMENT_PREFIX + id,
                        Component.text(governmentName(id)))));
        return new ListOption(GOVERNMENT, text.text(text.settings().governmentInputLabel()), choices);
    }

    private @NotNull ListOption sortOption() {
        OutstandingDebtsMenuSettings settings = text.settings();
        return new ListOption(SORT, text.text(settings.sortInputLabel()), List.of(
                new ListOption.Choice(OutstandingDebtsQuery.Sort.LARGEST.id(), text.text(settings.sortLargestLabel())),
                new ListOption.Choice(OutstandingDebtsQuery.Sort.OLDEST.id(), text.text(settings.sortOldestLabel())),
                new ListOption.Choice(OutstandingDebtsQuery.Sort.IN_PROGRESS.id(),
                        text.text(settings.sortInProgressLabel()))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull FineDebt debt) {
        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, plugin.payoutService()));
        values.put("%player_name%", debtorName(debt.debtor()));
        values.put("%government%", governmentName(debt.government()));
        Component label = text.row(values, debt.pendingAttemptCents().isPresent());
        return ListRow.button(label, (player, _) -> openDebt(player, debt));
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    /** Opens the debt as it stands now. A debt paid or forgiven since shows the list again saying so. */
    private void openDebt(@NotNull Player player, @NotNull FineDebt clicked) {
        FineDebt current = null;
        for (FineDebt held : debts.outstandingDebts(clicked.debtor())) {
            if (held.debtUuid().equals(clicked.debtUuid())) {
                current = held;
            }
        }
        if (current == null) {
            MenuNavigator.refresh(player, StatusLine.error(text.text(text.settings().goneStatusMiniMessage())));
            return;
        }
        DebtDetailMenu.open(player, plugin, debts, current, debtorName(current.debtor()),
                governmentName(current.government()));
    }
}
