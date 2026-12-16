package com.minecraftcitiesnetwork.homelandsecurity.fine;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenu;

/**
 * One outstanding debt, for staff, opened from a row of {@link OutstandingDebtsMenu}. It shows what
 * the fine was, what has been paid and refunded, what is left, and a payment in progress.
 * <p>
 * Jailing opens the jailing that levied the debt. It is left out when the debt names no jailing, or
 * when that jailing is no longer on the player's record. Open File opens the debtor's player file,
 * for a viewer who may read other players' records.
 */
public class DebtDetailMenu implements NavigableMenu {

    private final @NotNull FineHost plugin;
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
            @NotNull FineHost plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull FineDebt debt,
            @NotNull String debtorName,
            @NotNull String governmentName,
            @NotNull CriminalRecord record,
            @NotNull JailHistoryDto jailing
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

    /** A debt that names no jailing on the debtor's record. */
    private DebtDetailMenu(
            @NotNull FineHost plugin,
            @NotNull Player viewer,
            @NotNull FineDebts debts,
            @NotNull FineDebt debt,
            @NotNull String debtorName,
            @NotNull String governmentName
    ) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.debts = debts;
        this.debt = debt;
        this.debtorName = debtorName;
        this.governmentName = governmentName;
        this.record = null;
        this.jailing = null;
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
            @NotNull FineHost plugin,
            @NotNull FineDebts debts,
            @NotNull FineDebt debt,
            @NotNull String debtorName,
            @NotNull String governmentName
    ) {
        Optional<UUID> jailChange = debt.jailChangeUuid();
        CompletableFuture<Optional<CriminalRecord>> found = jailChange.isEmpty()
                ? CompletableFuture.completedFuture(Optional.empty())
                : plugin.playerRecordManager().findCriminalRecord(debt.debtor());
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP, found, record -> {
            DebtDetailMenu menu = record
                    .flatMap(entry -> jailChange.flatMap(change -> jailingOf(entry, change))
                            .map(jailing -> new DebtDetailMenu(plugin, viewer, debts, debt, debtorName, governmentName,
                                    entry, jailing)))
                    .orElseGet(() -> new DebtDetailMenu(plugin, viewer, debts, debt, debtorName, governmentName));
            return Opening.screen(menu);
        });
    }

    private static @NotNull Optional<JailHistoryDto> jailingOf(@NotNull CriminalRecord record, @NotNull UUID jailChange) {
        return record.jailHistory().stream().filter(entry -> entry.changeUuid().equals(jailChange)).findFirst();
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
        if (record == null || jailing == null) {
            return new DebtDetailMenu(plugin, viewer, debts, current(), debtorName, governmentName);
        }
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        ScreenText<DebtDetailMenuSettings> text = text();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, text.text(text.settings().detailMiniMessage()))),
                List.of(),
                List.of(openFileButton(current, text), jailingButton(current, text)),
                MenuDialogs.backExit(current, viewer));
    }

    /** The debtor's file. Left out for a viewer the file would refuse, so the button is never a dead click. */
    private @NotNull MenuButton openFileButton(@NotNull DialogStyle style,
                                                @NotNull ScreenText<DebtDetailMenuSettings> text) {
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().openFileLabel()),
                viewer, PlayerFileMenu::mayOpen, (player, _) -> openFile(player));
    }

    private void openFile(@NotNull Player player) {
        // A debt reached from the debtor's own file goes back to that file rather than opening a second.
        // A file the player may no longer see is not loaded at all.
        Predicate<NavigableMenu> file = menu -> PlayerFileMenu.isFileOf(menu, debt.debtor());
        if (PlayerFileMenu.mayOpen(player)) {
            MenuNavigator.completeOnto(plugin, player, StatusLine.none(), file, MenuNavigator.Placement.ON_TOP,
                    () -> PlayerFileMenu.load(player, plugin.recordHost(), debt.debtor(), debtorName));
        } else {
            MenuNavigator.completeOnto(player, StatusLine.none(), file);
        }
    }

    /** The jailing on the debtor's record. Left out for a viewer the record would refuse, as Open File is. */
    private @NotNull MenuButton jailingButton(@NotNull DialogStyle style, @NotNull ScreenText<DebtDetailMenuSettings> text) {
        if (record == null || jailing == null) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().jailingLabel()),
                viewer, player -> CriminalRecordMenu.mayRead(player, debt.debtor()), (player, _) -> openJailing(player));
    }

    private void openJailing(@NotNull Player player) {
        if (record == null || jailing == null) {
            player.closeDialog();
            return;
        }
        JailHistoryMenu.openEntry(player, plugin.jailHost(), record, debtorName, jailing);
    }

    private @NotNull ScreenText<DebtDetailMenuSettings> text() {
        if (text == null) {
            text = buildText();
        }
        return text;
    }

    private @NotNull ScreenText<DebtDetailMenuSettings> buildText() {
        DebtDetailMenuSettings settings = plugin.debtDetailMenuConfig();
        PayoutService payouts = plugin.payoutService();
        Optional<String> reason = debt.reason().filter(given -> !given.isBlank());
        OptionalLong pending = debt.pendingAttemptCents();

        Map<String, String> values = new HashMap<>(DebtPlaceholders.of(debt, payouts));
        values.put("%player_name%", debtorName);
        values.put("%government%", governmentName);
        values.put("%reason%", reason.orElseGet(() -> MiniMessageUtil.valueOr(settings.noReasonText(), "")));
        values.put("%refunded%", Cents.format(payouts, debt.refundedCents()));
        values.put("%in_progress%", pending.isEmpty()
                ? MiniMessageUtil.valueOr(settings.noPaymentText(), "") : Cents.format(payouts, pending.getAsLong()));
        return new ScreenText<>(settings, values);
    }
}
