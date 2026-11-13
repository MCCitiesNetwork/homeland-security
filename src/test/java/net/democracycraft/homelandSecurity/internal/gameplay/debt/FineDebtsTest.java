package net.democracycraft.homelandSecurity.internal.gameplay.debt;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.internal.data.config.game.FinesConfig;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Levying fines and collecting what is owed.
 * <p>
 * Every way this goes wrong takes somebody's money: twice for one fine, from the wrong debt, or after
 * staff forgave it. Treasury is a fake here that keeps balances in a map, so each test can say
 * exactly what a player holds and see exactly what was moved, and under which key.
 */
class FineDebtsTest {

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    private static final String CITY = "4021";
    private static final String GONE = "9999";

    private final Store store = new Store();
    private final Treasury treasury = new Treasury();
    private final Payouts payouts = new Payouts();
    private final Notices notices = new Notices();
    private final List<Event> events = new ArrayList<>();
    private long now = T0;
    private FinesConfig config = new FinesConfig(true, 30, null);

    private final FineDebts debts = new FineDebts(
            store,
            treasury,
            payouts,
            notices,
            events::add,
            () -> config,
            player -> true,
            Runnable::run,
            () -> now,
            ComponentLogger.logger("FineDebtsTest"));

    @Test
    @DisplayName("a levy takes what the balance holds and leaves the rest owed")
    void aLevyTakesWhatTheBalanceHolds() {
        treasury.balance(ALICE, 30_000L);

        long taken = debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();

        assertThat(taken).isEqualTo(30_000L);
        assertThat(treasury.balanceOf(ALICE)).isZero();
        assertThat(treasury.paidTo(CITY)).isEqualTo(30_000L);
        assertThat(debts.outstandingCents(ALICE)).isEqualTo(50_000L);
        assertThat(notices.levied).containsExactly("Murder of Steve 80000 30000 50000");
    }

    @Test
    @DisplayName("the amount is written down before it is sent, and the debt before anything")
    void theAmountIsSavedBeforeItIsSent() {
        treasury.balance(ALICE, 30_000L);

        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();

        assertThat(store.history).extracting(FineDebt::pendingAttemptCents)
                .as("levied, then the amount about to be sent, then confirmed")
                .containsExactly(null, 30_000L, null);
        assertThat(treasury.transfers).hasSize(1);
        assertThat(store.history.get(2).paidCents()).isEqualTo(30_000L);
    }

    @Test
    @DisplayName("money arriving later is collected, and the debt settles and leaves memory")
    void laterMoneySettlesTheDebt() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();
        treasury.balance(ALICE, 100_000L);

        long taken = debts.collect(ALICE).join();

        assertThat(taken).isEqualTo(80_000L);
        assertThat(treasury.balanceOf(ALICE)).isEqualTo(20_000L);
        assertThat(debts.outstandingCents(ALICE)).isZero();
        assertThat(debts.outstandingDebts(ALICE)).isEmpty();
        assertThat(store.saved(store.onlyDebt()).settled()).isTrue();
        assertThat(notices.collected).containsExactly("80000 0");
    }

    @Test
    @DisplayName("the oldest debt is paid first, and collection stops where the balance runs out")
    void oldestFirstUntilTheBalanceRunsOut() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 50_000L, named("first-jailing"), "Trespass").join();
        now += 60_000;
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 30_000L, named("second-jailing"), "Assault").join();
        treasury.balance(ALICE, 60_000L);

        debts.collect(ALICE).join();

        List<FineDebt> left = debts.outstandingDebts(ALICE);
        assertThat(left).extracting(FineDebt::reason).containsExactly("Assault");
        assertThat(left.getFirst().paidCents()).isEqualTo(10_000L);
        assertThat(debts.outstandingCents(ALICE)).isEqualTo(20_000L);
    }

    @Test
    @DisplayName("every debt of every debtor is counted without copying them, and a settled one stops counting")
    void theOutstandingDebtCountAddsUpEveryDebtor() {
        assertThat(debts.outstandingDebtCount()).isZero();
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 50_000L, named("first-jailing"), "Trespass").join();
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 30_000L, named("second-jailing"), "Assault").join();
        debts.levy(BOB, Optional.of(CITY), "jail-a", 20_000L, named("third-jailing"), "Theft").join();

        assertThat(debts.outstandingDebtCount()).isEqualTo(3);
        assertThat(debts.allOutstandingDebts()).hasSize(debts.outstandingDebtCount());

        treasury.balance(BOB, 20_000L);
        debts.collect(BOB).join();

        assertThat(debts.outstandingDebtCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("two collections asked for at once run as one, so nothing is read or taken twice")
    void concurrentCollectionsCollapse() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();
        treasury.balance(ALICE, 80_000L);
        treasury.holdBalanceReads = true;

        CompletableFuture<Long> first = debts.collect(ALICE);
        CompletableFuture<Long> second = debts.collect(ALICE);
        treasury.releaseBalanceReads();

        assertThat(second).isSameAs(first);
        assertThat(first.join()).isEqualTo(80_000L);
        assertThat(treasury.transfers).hasSize(1);
    }

    @Test
    @DisplayName("forgiving settles every debt and moves no money")
    void forgivingMovesNoMoney() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 50_000L, named("first-jailing"), "Trespass").join();
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 30_000L, named("second-jailing"), "Assault").join();

        long forgiven = debts.forgive(ALICE, "player:Chief");
        treasury.balance(ALICE, 100_000L);
        debts.collect(ALICE).join();

        assertThat(forgiven).isEqualTo(80_000L);
        assertThat(treasury.transfers).isEmpty();
        assertThat(treasury.balanceOf(ALICE)).isEqualTo(100_000L);
        assertThat(store.rows.values()).allMatch(FineDebt::settled);
    }

    @Test
    @DisplayName("a refused transfer clears the pending amount and the next attempt gets a new key")
    void aRefusedTransferClearsThePendingAmount() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();
        treasury.balance(ALICE, 20_000L);
        treasury.nextResult = FineCollectionService.Result.REFUSED;

        debts.collect(ALICE).join();
        debts.collect(ALICE).join();

        FineDebt debt = debts.outstandingDebts(ALICE).getFirst();
        assertThat(debt.pendingAttemptCents()).isNull();
        assertThat(debt.paidCents()).isEqualTo(20_000L);
        assertThat(treasury.transfers).extracting(Transfer::key).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("a pending amount a crash left is sent again as it was, under the same key")
    void aPendingAmountIsRetriedExactly() {
        FineDebt leftByCrash = new FineDebt(named("debt"), ALICE, CITY, named("jailing"), "Murder of Steve",
                80_000L, 10_000L, 0L, T0, null, 3, 25_000L);
        store.rows.put(leftByCrash.debtUuid(), leftByCrash);
        debts.load().join();
        treasury.balance(ALICE, 1_000_000L);

        debts.collect(ALICE).join();

        Transfer retry = treasury.transfers.getFirst();
        assertThat(retry.cents()).as("never a fresh amount worked out from the balance").isEqualTo(25_000L);
        assertThat(retry.key()).isEqualTo(leftByCrash.attemptKey());
        assertThat(treasury.balanceReads).as("the balance is not read for an attempt already sent").isZero();
    }

    @Test
    @DisplayName("a pending amount that cannot be confirmed is left alone rather than guessed at")
    void anUnconfirmedRetryIsLeftAlone() {
        FineDebt leftByCrash = new FineDebt(named("debt"), ALICE, CITY, named("jailing"), "Murder of Steve",
                80_000L, 10_000L, 0L, T0, null, 3, 25_000L);
        store.rows.put(leftByCrash.debtUuid(), leftByCrash);
        debts.load().join();
        treasury.balance(ALICE, 1_000_000L);
        treasury.nextResult = FineCollectionService.Result.REFUSED;

        debts.collect(ALICE).join();
        debts.collect(ALICE).join();

        assertThat(treasury.transfers).hasSize(1);
        assertThat(debts.outstandingDebts(ALICE).getFirst().pendingAttemptCents())
                .as("still on the row, for staff to check").isEqualTo(25_000L);
    }

    @Test
    @DisplayName("a debt owed to a government with no account is skipped, and the next one is still collected")
    void aDebtWithNoGovernmentIsSkipped() {
        debts.levy(ALICE, Optional.of(GONE), "jail-a", 50_000L, named("first-jailing"), "Trespass").join();
        now += 60_000;
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 30_000L, named("second-jailing"), "Assault").join();
        treasury.balance(ALICE, 100_000L);

        debts.collect(ALICE).join();
        debts.collect(ALICE).join();

        assertThat(treasury.paidTo(CITY)).isEqualTo(30_000L);
        assertThat(treasury.transfers).filteredOn(transfer -> transfer.government().equals(GONE))
                .as("tried once, then left until a restart").hasSize(1);
        assertThat(debts.outstandingCents(ALICE)).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("a debt whose amount could not be saved is not sent")
    void anUnsavedAmountIsNotSent() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();
        treasury.balance(ALICE, 80_000L);
        store.failSaves = true;

        debts.collect(ALICE).join();

        assertThat(treasury.transfers).isEmpty();
        assertThat(treasury.balanceOf(ALICE)).isEqualTo(80_000L);
    }

    @Test
    @DisplayName("a jail naming no government falls back to the configured one")
    void aJailWithNoGovernmentUsesTheDefault() {
        config = new FinesConfig(true, 30, CITY);
        treasury.balance(ALICE, 80_000L);

        debts.levy(ALICE, Optional.empty(), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();

        assertThat(treasury.paidTo(CITY)).isEqualTo(80_000L);
    }

    @Test
    @DisplayName("with no government anywhere, nothing is levied rather than a debt nobody can be paid")
    void noGovernmentLeviesNothing() {
        debts.levy(ALICE, Optional.empty(), "jail-a", 80_000L, named("jailing"), "Murder of Steve").join();

        assertThat(store.rows).isEmpty();
        assertThat(debts.outstandingCents(ALICE)).isZero();
    }

    @Test
    @DisplayName("with fines switched off nothing is levied, but what is owed is still collected")
    void finesOffLevyNothingButStillCollect() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 50_000L, named("first-jailing"), "Trespass").join();
        config = new FinesConfig(false, 30, null);
        treasury.balance(ALICE, 100_000L);

        debts.levy(ALICE, Optional.of(CITY), "jail-a", 30_000L, named("second-jailing"), "Assault").join();
        debts.collect(ALICE).join();

        assertThat(store.rows).hasSize(1);
        assertThat(treasury.paidTo(CITY)).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("nothing is levied for a fine of zero")
    void aZeroFineLeviesNothing() {
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 0L, named("jailing"), "Loitering").join();

        assertThat(store.rows).isEmpty();
        assertThat(notices.levied).isEmpty();
    }

    @Test
    @DisplayName("erasing a whole paid jailing refunds what was paid, from the government that got it")
    void erasingAPaidJailingRefundsIt() {
        UUID jailing = named("jailing");
        treasury.balance(ALICE, 80_000L);
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, jailing, "Murder of Steve").join();

        long refunded = debts.eraseShares(ALICE, Map.of(jailing, FineDebts.WHOLE_DEBT), "Refund").join();

        assertThat(refunded).isEqualTo(80_000L);
        assertThat(payouts.paid).containsExactly(CITY + " " + ALICE + " 800.0");
        assertThat(store.saved(store.onlyDebt()).refundedCents()).isEqualTo(80_000L);
        assertThat(notices.refunded).containsExactly("80000");
    }

    @Test
    @DisplayName("erasing part of a jailing cancels the unpaid part first and refunds nothing while it can")
    void erasingPartOfAJailingCancelsUnpaidFirst() {
        UUID jailing = named("jailing");
        treasury.balance(ALICE, 30_000L);
        debts.levy(ALICE, Optional.of(CITY), "jail-a", 80_000L, jailing, "Murder of Steve, Trespass").join();

        long refunded = debts.eraseShares(ALICE, Map.of(jailing, 50_000L), "Refund").join();

        assertThat(refunded).isZero();
        assertThat(payouts.paid).isEmpty();
        assertThat(debts.outstandingCents(ALICE)).as("the rest was already paid").isZero();
    }

    @Test
    @DisplayName("erasing one player's case never touches another player's fine from a jailing of the same id")
    void erasingIsScopedToTheDebtor() {
        UUID jailing = named("jailing");
        debts.levy(BOB, Optional.of(CITY), "jail-a", 40_000L, jailing, "Arson").join();

        debts.eraseShares(ALICE, Map.of(jailing, FineDebts.WHOLE_DEBT), "Refund").join();

        assertThat(debts.outstandingCents(BOB)).isEqualTo(40_000L);
    }

    private record Transfer(@NotNull UUID payer, @NotNull String government, long cents, @NotNull String key) {
    }

    /** Balances in a map; {@link #GONE} has no account. */
    private static final class Treasury implements FineCollectionService {

        private final Map<UUID, Long> balances = new HashMap<>();
        private final Map<String, Long> governments = new HashMap<>();
        private final List<Transfer> transfers = new ArrayList<>();
        private final List<Runnable> heldReads = new ArrayList<>();
        private @Nullable Result nextResult;
        private boolean holdBalanceReads;
        private int balanceReads;

        void balance(UUID player, long cents) {
            balances.put(player, cents);
        }

        long balanceOf(UUID player) {
            return balances.getOrDefault(player, 0L);
        }

        long paidTo(String government) {
            return governments.getOrDefault(government, 0L);
        }

        void releaseBalanceReads() {
            holdBalanceReads = false;
            List<Runnable> held = List.copyOf(heldReads);
            heldReads.clear();
            held.forEach(Runnable::run);
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public @NotNull CompletableFuture<Long> amountToTake(@NotNull UUID payer, long upToCents) {
            balanceReads++;
            CompletableFuture<Long> amount = new CompletableFuture<>();
            Runnable read = () -> amount.complete(Math.min(balanceOf(payer), upToCents));
            if (holdBalanceReads) {
                heldReads.add(read);
            } else {
                read.run();
            }
            return amount;
        }

        @Override
        public @NotNull CompletableFuture<Result> transfer(
                @NotNull UUID payer, @NotNull String government, long cents,
                @NotNull String ledgerMessage, @NotNull String attemptKey) {
            transfers.add(new Transfer(payer, government, cents, attemptKey));
            if (nextResult != null) {
                Result forced = nextResult;
                nextResult = null;
                return CompletableFuture.completedFuture(forced);
            }
            if (government.equals(GONE)) {
                return CompletableFuture.completedFuture(Result.NO_GOVERNMENT);
            }
            if (balanceOf(payer) < cents) {
                return CompletableFuture.completedFuture(Result.NOTHING_TO_TAKE);
            }
            balances.put(payer, balanceOf(payer) - cents);
            governments.merge(government, cents, Long::sum);
            return CompletableFuture.completedFuture(Result.COLLECTED);
        }

        @Override
        public @NotNull CompletableFuture<@Nullable String> displayName(@NotNull String government) {
            return CompletableFuture.completedFuture(null);
        }
    }

    /** Keeps rows by id, and every save in order. */
    private static final class Store implements FineDebtStore {

        private final Map<UUID, FineDebt> rows = new LinkedHashMap<>();
        private final List<FineDebt> history = new ArrayList<>();
        private boolean failSaves;

        FineDebt saved(UUID debt) {
            return rows.get(debt);
        }

        UUID onlyDebt() {
            assertThat(rows).hasSize(1);
            return rows.keySet().iterator().next();
        }

        @Override
        public @NotNull CompletableFuture<Void> save(@NotNull FineDebt debt) {
            if (failSaves) {
                return CompletableFuture.failedFuture(new IllegalStateException("database is down"));
            }
            rows.put(debt.debtUuid(), debt);
            history.add(debt);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<List<FineDebt>> loadUnsettled() {
            return CompletableFuture.completedFuture(rows.values().stream().filter(debt -> !debt.settled()).toList());
        }

        @Override
        public @NotNull CompletableFuture<List<FineDebt>> loadByJailing(@NotNull UUID jailChangeUuid) {
            return CompletableFuture.completedFuture(rows.values().stream()
                    .filter(debt -> jailChangeUuid.equals(debt.jailChangeUuid())).toList());
        }
    }

    private static final class Payouts implements PayoutService {

        private final List<String> paid = new ArrayList<>();

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public @NotNull CompletableFuture<PayoutResult> pay(
                @NotNull String government, @NotNull UUID recipient, double amount, @NotNull String ledgerMessage) {
            paid.add(government + " " + recipient + " " + amount);
            return CompletableFuture.completedFuture(PayoutResult.SUCCESS);
        }

        @Override
        public @NotNull String format(double amount) {
            return String.valueOf(amount);
        }
    }

    private static final class Notices implements FineNotices {

        private final List<String> levied = new ArrayList<>();
        private final List<String> collected = new ArrayList<>();
        private final List<String> refunded = new ArrayList<>();

        @Override
        public void levied(@NotNull UUID debtor, @Nullable String reason, long fineCents, long takenCents, long owedCents) {
            levied.add(reason + " " + fineCents + " " + takenCents + " " + owedCents);
        }

        @Override
        public void collected(@NotNull UUID debtor, long takenCents, long owedCents) {
            collected.add(takenCents + " " + owedCents);
        }

        @Override
        public void refunded(@NotNull UUID debtor, long refundCents) {
            refunded.add(String.valueOf(refundCents));
        }
    }
}
