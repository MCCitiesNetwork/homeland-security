package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PayAllConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before a player pays their fines from My Debts, and states what their balance covers now.
 * <p>
 * The balance is read the way a collection reads it, through
 * {@link FineCollectionService#amountToTake}, which reads and never moves money. Confirming pays
 * through {@link FineDebts#collect}, the same path as {@code /debt pay}, and lands back on My Debts
 * with what was taken.
 */
public class PayAllConfirmMenu extends ConfirmScreen {

    private final @NotNull Player viewer;
    private final @NotNull FineDebts debts;
    private final @NotNull PayAllQuote quote;
    private final @NotNull ScreenText<PayAllConfirmMenuSettings> text;

    private PayAllConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer, @NotNull FineDebts debts,
                              @NotNull PayAllQuote quote) {
        super(plugin);
        this.viewer = viewer;
        this.debts = debts;
        this.quote = quote;
        this.text = text(plugin, viewer, quote);
    }

    /**
     * Reads what the player's balance covers, then opens the confirmation on top of My Debts. When
     * nothing is owed, fines cannot be paid now, or the balance covers none of it, My Debts is shown
     * again with a line saying so. Main thread.
     */
    public static void open(@NotNull Player player, @NotNull HomelandSecurity plugin, @NotNull FineDebts debts) {
        UUID debtor = player.getUniqueId();
        long owed = debts.outstandingCents(debtor);
        ScreenText<PayAllConfirmMenuSettings> text = text(plugin, player, PayAllQuote.of(owed, 0L));
        if (owed <= 0L) {
            MenuNavigator.refuse(plugin, player, MenuNavigator.Placement.ON_TOP,
                    StatusLine.error(text.text(text.settings().nothingOwedStatusMiniMessage())));
            return;
        }
        FineCollectionService collection = plugin.getFineCollectionService();
        if (!collection.isAvailable()) {
            MenuNavigator.refuse(plugin, player, MenuNavigator.Placement.ON_TOP,
                    StatusLine.error(text.text(text.settings().unavailableStatusMiniMessage())));
            return;
        }

        MenuNavigator.show(plugin, player, MenuNavigator.Placement.ON_TOP,
                collection.amountToTake(debtor, owed).exceptionally(_ -> 0L), balance -> {
                    // Read again: a collection can have run while the balance was read.
                    PayAllQuote quote = PayAllQuote.of(debts.outstandingCents(debtor), balance == null ? 0L : balance);
                    if (quote.coverage() == PayAllQuote.Coverage.NONE) {
                        ScreenText<PayAllConfirmMenuSettings> none = text(plugin, player, quote);
                        return Opening.refused(StatusLine.error(none.text(none.settings().coversNoneMiniMessage())));
                    }
                    return Opening.screen(new PayAllConfirmMenu(plugin, player, debts, quote));
                });
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PayAllConfirmMenu(plugin, viewer, debts, quote);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        PayAllConfirmMenuSettings settings = text.settings();
        return List.of(MenuDialogs.text(style, text.text(quote.coverage() == PayAllQuote.Coverage.ALL
                ? settings.coversAllMiniMessage() : settings.coversPartMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return MyDebtsMenu.PERMISSION.has(player);
    }

    /**
     * Asks again whether there is anything to pay and whether it can be paid, then pays through
     * {@link FineDebts#collect}. Lands on My Debts with what was taken.
     */
    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(
            @NotNull Player player, @NotNull DialogResponseView response) {
        UUID debtor = player.getUniqueId();
        PayAllConfirmMenuSettings settings = text.settings();
        if (debts.outstandingCents(debtor) <= 0L) {
            return Outcome.error(text.text(settings.nothingOwedStatusMiniMessage()),
                    MyDebtsMenu.class).now();
        }
        if (!plugin.getFineCollectionService().isAvailable()) {
            return Outcome.error(text.text(settings.unavailableStatusMiniMessage()),
                    MyDebtsMenu.class).now();
        }

        // What is left is read on the main thread, where the debts change.
        PayoutService payouts = plugin.getPayoutService();
        return debts.collect(debtor).thenApplyAsync(taken -> {
            long took = taken == null ? 0L : taken;
            long owed = debts.outstandingCents(debtor);
            String owedText = Cents.format(payouts, owed);
            if (took <= 0L) {
                return Outcome.error(text.text(settings.nothingTakenStatusMiniMessage(),
                        Map.of("%owed%", owedText)), MyDebtsMenu.class);
            }
            String paid = Cents.format(payouts, took);
            return owed <= 0L
                    ? Outcome.ok(text.text(settings.paidInFullStatusMiniMessage(),
                            Map.of("%paid%", paid)), MyDebtsMenu.class)
                    : Outcome.ok(text.text(settings.paidStatusMiniMessage(),
                            Map.of("%paid%", paid, "%owed%", owedText)), MyDebtsMenu.class);
        }, mainThread(player));
    }

    /** The screen's text for {@code player} and {@code quote}. */
    private static @NotNull ScreenText<PayAllConfirmMenuSettings> text(
            @NotNull HomelandSecurity plugin, @NotNull Player player, @NotNull PayAllQuote quote) {
        PayoutService payouts = plugin.getPayoutService();
        return new ScreenText<>(plugin.getPayAllConfirmMenuConfig(), Map.of(
                "%player_name%", player.getName(),
                "%owed%", Cents.format(payouts, quote.owedCents()),
                "%covered%", Cents.format(payouts, quote.coveredCents()),
                "%left%", Cents.format(payouts, quote.leftCents())));
    }
}
