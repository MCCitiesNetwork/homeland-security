package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.ChatFineNotices;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.MyDebtsMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListQuery;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The fines a player still owes, oldest first, a page at a time. Each fine is a line of the body,
 * since there is nothing to open for one. Pay All opens {@link PayAllConfirmMenu}.
 * <p>
 * The fines are read from {@link FineDebts} each time the screen is built, so a payment shows as
 * soon as the player lands back here.
 */
public class MyDebtsMenu extends ListScreen<FineDebt> {

    /** Who may see their own debts: this list, Pay All, My Status's My Debts and {@code /debt}. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.DEBT;

    private static final Comparator<FineDebt> OLDEST_FIRST = Comparator.comparingLong(FineDebt::leviedAtEpochMs);

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull FineDebts debts;
    private final @NotNull ScreenText<MyDebtsMenuSettings> text;

    private MyDebtsMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer, @NotNull FineDebts debts,
                        @NotNull ListView view) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.debts = debts;
        this.text = new ScreenText<>(plugin.getMyDebtsMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /**
     * Opens My Debts where {@code placement} says: the root for {@code /debt}, on top for Home. Until the
     * debts have loaded, the screen asked from says the system is not ready. Main thread.
     */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        FineDebts debts = plugin.findFineDebts().orElse(null);
        if (debts == null) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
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
        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, plugin.getPayoutService()));
        values.put("%reason%", ChatFineNotices.readableReason(debt.reason()));
        return ListRow.text(text.text(text.settings().rowMiniMessage(), values));
    }

    /** What they owe in total, and that fines cannot be paid now when the economy is not connected. */
    @Override
    protected @NotNull List<? extends @Nullable DialogBody> header(@NotNull DialogStyle style) {
        if (shown().total() == 0) {
            return List.of();
        }
        return Arrays.asList(
                MenuDialogs.text(style, text.text(text.settings().owedMiniMessage(), Map.of(
                        "%owed%", Cents.format(plugin.getPayoutService(), debts.outstandingCents(viewer.getUniqueId())),
                        "%count%", String.valueOf(shown().total())))),
                available() ? null : MenuDialogs.text(style, text.text(text.settings().unavailableMiniMessage())));
    }

    @Override
    protected @NotNull List<? extends @Nullable MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        boolean owes = shown().total() > 0;
        return Collections.singletonList(owes && available()
                ? MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().payAllLabel()), null,
                        (player, _) -> payAll(player))
                : null);
    }

    private boolean available() {
        return plugin.getFineCollectionService().isAvailable();
    }

    /** Opens the confirmation, which reads the balance first. */
    private void payAll(@NotNull Player player) {
        PayAllConfirmMenu.open(player, plugin, debts);
    }
}
