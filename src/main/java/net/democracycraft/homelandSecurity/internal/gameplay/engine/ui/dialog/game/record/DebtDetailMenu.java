package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.DebtDetailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailHistoryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * One outstanding debt, for staff, opened from a row of {@link OutstandingDebtsMenu}. It shows what
 * the fine was, what has been paid and refunded, what is left, and a payment in progress.
 * <p>
 * Jailing opens the jailing that levied the debt. It is left out when the debt names no jailing, or
 * when that jailing is no longer on the player's record. Open File opens the debtor's player file,
 * for a viewer who may read other players' records.
 */
public class DebtDetailMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull FineDebts debts;
    private final @NotNull FineDebt debt;
    private final @NotNull String debtorName;
    private final @NotNull String governmentName;
    private final @Nullable CriminalRecord record;
    private final @Nullable JailHistoryDto jailing;

    /** Built the first time it is needed, on the main thread: it formats money through the payout service. */
    private @Nullable ScreenText<DebtDetailMenuSettings> text;

    private DebtDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull FineDebt debt,
            @NotNull String debtorName,
            @NotNull String governmentName,
            @Nullable CriminalRecord record,
            @Nullable JailHistoryDto jailing
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.debts = debts;
        this.debt = debt;
        this.debtorName = debtorName;
        this.governmentName = governmentName;
        this.record = record;
        this.jailing = jailing;
    }

    /**
     * Finds the jailing the debt names on the debtor's record, then opens the debt on top of the
     * current screen. Main thread.
     *
     * @param debtorName     the debtor's name, already looked up
     * @param governmentName what the government is called, already looked up
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull FineDebts debts,
            @NotNull FineDebt debt,
            @NotNull String debtorName,
            @NotNull String governmentName
    ) {
        UUID jailChange = debt.jailChangeUuid();
        CompletableFuture<Optional<CriminalRecord>> found = jailChange == null
                ? CompletableFuture.completedFuture(Optional.empty())
                : plugin.getPlayerRecordManager().findCriminalRecord(debt.debtor());
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP, found, record -> {
            JailHistoryDto jailing = record.flatMap(entry -> jailingOf(entry, jailChange)).orElse(null);
            return Opening.screen(new DebtDetailMenu(plugin, viewer, debts, debt, debtorName, governmentName,
                    jailing == null ? null : record.get(), jailing));
        });
    }

    private static @NotNull Optional<JailHistoryDto> jailingOf(@NotNull CriminalRecord record, @NotNull UUID jailChange) {
        return record.getJailHistory().stream().filter(entry -> entry.changeUuid().equals(jailChange)).findFirst();
    }

    /** The debt as it stands now, or as it was last seen once it is no longer outstanding. */
    private @NotNull FineDebt current() {
        for (FineDebt held : debts.outstandingDebts(debt.debtor())) {
            if (held.debtUuid().equals(debt.debtUuid())) {
                return held;
            }
        }
        return debt;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DebtDetailMenu(plugin, viewer, debts, current(), debtorName, governmentName, record, jailing);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return OutstandingDebtsMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        ScreenText<DebtDetailMenuSettings> text = text();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().detailMiniMessage()))),
                List.of(),
                Arrays.asList(openFileButton(current, text), jailingButton(current, text)),
                MenuDialogs.backExit(current, viewer));
    }

    /** The debtor's file. Left out for a viewer the file would refuse, so the button is never a dead click. */
    private @Nullable MenuButton openFileButton(@NotNull DialogStyle style,
                                                @NotNull ScreenText<DebtDetailMenuSettings> text) {
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().openFileLabel()), null,
                viewer, PlayerFileMenu::mayOpen, (player, _) -> openFile(player));
    }

    private void openFile(@NotNull Player player) {
        // A debt reached from the debtor's own file goes back to that file rather than opening a second.
        // A file the player may no longer see is not loaded at all.
        MenuNavigator.completeOnto(plugin, player, null, menu -> PlayerFileMenu.isFileOf(menu, debt.debtor()),
                MenuNavigator.Placement.ON_TOP, PlayerFileMenu.mayOpen(player)
                        ? () -> PlayerFileMenu.load(player, plugin, debt.debtor(), debtorName)
                        : null);
    }

    /** The jailing on the debtor's record. Left out for a viewer the record would refuse, as Open File is. */
    private @Nullable MenuButton jailingButton(@NotNull DialogStyle style, @NotNull ScreenText<DebtDetailMenuSettings> text) {
        if (record == null || jailing == null) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().jailingLabel()), null,
                viewer, player -> CriminalRecordMenu.mayRead(player, debt.debtor()), (player, _) -> openJailing(player));
    }

    private void openJailing(@NotNull Player player) {
        if (record == null || jailing == null) {
            player.closeDialog();
            return;
        }
        JailHistoryMenu.openEntry(player, plugin, record, debtorName, jailing);
    }

    private @NotNull ScreenText<DebtDetailMenuSettings> text() {
        if (text == null) {
            text = buildText();
        }
        return text;
    }

    private @NotNull ScreenText<DebtDetailMenuSettings> buildText() {
        DebtDetailMenuSettings settings = plugin.getDebtDetailMenuConfig();
        PayoutService payouts = plugin.getPayoutService();
        String reason = debt.reason();
        Long pending = debt.pendingAttemptCents();

        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, payouts));
        values.put("%player_name%", debtorName);
        values.put("%government%", governmentName);
        values.put("%reason%", reason == null || reason.isBlank()
                ? MiniMessageUtil.valueOr(settings.noReasonText(), "") : reason);
        values.put("%refunded%", Cents.format(payouts, debt.refundedCents()));
        values.put("%in_progress%", pending == null
                ? MiniMessageUtil.valueOr(settings.noPaymentText(), "") : Cents.format(payouts, pending));
        return new ScreenText<>(settings, values);
    }
}
