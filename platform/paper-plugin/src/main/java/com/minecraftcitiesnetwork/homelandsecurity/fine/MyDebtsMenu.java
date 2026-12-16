package com.minecraftcitiesnetwork.homelandsecurity.fine;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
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
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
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
 * The fines a player still owes, oldest first, a page at a time. Each fine is a line of the body,
 * since there is nothing to open for one. Pay All opens {@link PayAllConfirmMenu}.
 * <p>
 * The fines are read from {@link FineDebts} each time the screen is built, so a payment shows as
 * soon as the player lands back here.
 */
public class MyDebtsMenu extends ListScreen<FineDebt> {

    /** Who may see their own debts: this list, Pay All, My Status's My Debts and {@code /debt}. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.DEBT;

    private static final @NotNull Comparator<FineDebt> OLDEST_FIRST = Comparator.comparingLong(FineDebt::leviedAtEpochMs);

    private final @NotNull FineHost plugin;
    private final @NotNull FineDebts debts;
    private final @NotNull ScreenText<MyDebtsMenuSettings> text;

    private MyDebtsMenu(@NotNull FineHost plugin, @NotNull Player viewer, @NotNull FineDebts debts,
                        @NotNull ListView view) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.debts = debts;
        this.text = new ScreenText<>(plugin.myDebtsMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /**
     * Opens My Debts where {@code placement} says: the root for {@code /debt}, on top for Home. Until the
     * debts have loaded, the screen asked from says the system is not ready. Main thread.
     */
    public static void open(@NotNull Player viewer, @NotNull FineHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        Optional<FineDebts> debtsFound = plugin.findFineDebts();
        if (debtsFound.isEmpty()) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        FineDebts debts = debtsFound.orElseThrow();
        MenuNavigator.show(plugin, viewer, placement,
                Pending.now(new MyDebtsMenu(plugin, viewer, debts, ListView.FIRST)));
    }

    @Override
    protected @NotNull Collection<FineDebt> items() {
        return debts.outstandingDebts(viewer.getUniqueId());
    }

    @Override
    protected @NotNull ListScreen<FineDebt> at(@NotNull ListView view) {
        return new MyDebtsMenu(plugin, viewer, debts, view);
    }

    @Override
    protected @NotNull ListQuery<FineDebt> query(@NotNull ListView view) {
        return new ListQuery<>("", List.of(), OLDEST_FIRST, view.page());
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noneMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull FineDebt debt) {
        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, plugin.payoutService()));
        values.put("%reason%", debt.reason().map(ChatFineNotices::readableReason).orElseGet(ChatFineNotices::noReason));
        return ListRow.text(text.text(text.settings().rowMiniMessage(), values));
    }

    /** What they owe in total, and that fines cannot be paid now when the economy is not connected. */
    @Override
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        if (shown().total() == 0) {
            return List.of();
        }
        return List.of(
                MenuDialogs.text(style, text.text(text.settings().owedMiniMessage(), Map.of(
                        "%owed%", Cents.format(plugin.payoutService(), debts.outstandingCents(viewer.getUniqueId())),
                        "%count%", String.valueOf(shown().total())))),
                available() ? MenuDialogs.noLine()
                        : MenuDialogs.text(style, text.text(text.settings().unavailableMiniMessage())));
    }

    @Override
    protected @NotNull List<? extends MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        boolean owes = shown().total() > 0;
        return List.of(owes && available()
                ? MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().payAllLabel()),
                        (player, _) -> payAll(player))
                : MenuButton.none());
    }

    private boolean available() {
        return plugin.fineCollectionService().isAvailable();
    }

    /** Opens the confirmation, which reads the balance first. */
    private void payAll(@NotNull Player player) {
        PayAllConfirmMenu.open(player, plugin, debts);
    }
}
