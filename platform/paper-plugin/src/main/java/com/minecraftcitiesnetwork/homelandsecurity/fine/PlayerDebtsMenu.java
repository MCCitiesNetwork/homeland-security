package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListQuery;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The fines one player still owes, for staff, oldest first. Each row opens {@link DebtDetailMenu}.
 * <p>
 * The debts are read from {@link FineDebts} each time the screen is built. The governments' names are
 * looked up once, when the list opens, so building it never waits.
 */
public class PlayerDebtsMenu extends ListScreen<FineDebt> {

    private static final @NotNull Comparator<FineDebt> OLDEST_FIRST = Comparator.comparingLong(FineDebt::leviedAtEpochMs)
            .thenComparing(FineDebt::debtUuid);

    private final @NotNull FineHost plugin;
    private final @NotNull FineDebts debts;
    private final @NotNull UUID debtor;
    private final @NotNull String debtorName;
    private final @NotNull Map<String, String> governmentNames;
    private final @NotNull ScreenText<PlayerDebtsMenuSettings> text;

    private PlayerDebtsMenu(
            @NotNull FineHost plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull UUID debtor,
            @NotNull String debtorName,
            @NotNull Map<String, String> governmentNames,
            @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.debts = debts;
        this.debtor = debtor;
        this.debtorName = debtorName;
        this.governmentNames = Map.copyOf(governmentNames);
        this.text = new ScreenText<>(plugin.playerDebtsMenuConfig(), Map.of("%player_name%", debtorName));
    }

    /** Looks up the governments' names, then opens the list on top of the player file. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull FineHost plugin, @NotNull FineDebts debts,
                            @NotNull UUID debtor, @NotNull String debtorName) {
        Set<String> governments = new HashSet<>();
        for (FineDebt debt : debts.outstandingDebts(debtor)) {
            governments.add(debt.government());
        }
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP,
                NameLookups.all(plugin::homelandDatabase, governments, plugin.fineCollectionService()::displayName), names ->
                        Opening.screen(new PlayerDebtsMenu(plugin, viewer, debts, debtor, debtorName, names, ListView.FIRST)));
    }

    @Override
    protected @NotNull Collection<FineDebt> items() {
        return debts.outstandingDebts(debtor);
    }

    @Override
    protected @NotNull ListScreen<FineDebt> at(@NotNull ListView view) {
        return new PlayerDebtsMenu(plugin, viewer, debts, debtor, debtorName, governmentNames, view);
    }

    @Override
    protected @NotNull ListQuery<FineDebt> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(), OLDEST_FIRST, view.page());
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noneMiniMessage());
    }

    /** What the player owes in total, above the rows. */
    @Override
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        if (shown().total() == 0) {
            return List.of();
        }
        return List.of(MenuDialogs.text(style, text.text(text.settings().owedLine(), Map.of(
                "%owed%", Cents.format(plugin.payoutService(), debts.outstandingCents(debtor)),
                "%count%", String.valueOf(shown().total())))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull FineDebt debt) {
        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, plugin.payoutService()));
        values.put("%government%", governmentName(debt.government()));
        return ListRow.button(text.text(text.settings().rowMiniMessage(), values), (player, _) -> openDebt(player, debt));
    }

    private @NotNull String governmentName(@NotNull String government) {
        String name = governmentNames.get(government);
        return name != null ? name : text.settings().unnamedGovernmentText();
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return OutstandingDebtsMenu.PERMISSION.has(player);
    }

    /** Opens the debt as it stands now. A debt paid or forgiven since shows the list again saying so. */
    private void openDebt(@NotNull Player player, @NotNull FineDebt clicked) {
        FineDebt current = null;
        for (FineDebt held : debts.outstandingDebts(debtor)) {
            if (held.debtUuid().equals(clicked.debtUuid())) {
                current = held;
            }
        }
        if (current == null) {
            MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(text.settings().goneStatus())));
            return;
        }
        DebtDetailMenu.open(player, plugin, debts, current, debtorName, governmentName(current.government()));
    }
}
