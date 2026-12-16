package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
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
    private FinesSettings config = new FinesSettings(true, 30, "");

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
            Loggers.quiet("FineDebtsTest"));

    @Test
    @DisplayName("a levy takes what the balance holds and leaves the rest owed")
    void aLevyTakesWhatTheBalanceHolds() {
        treasury.balance(Players.ALICE, 30_000L);

        long taken = debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(taken).isEqualTo(30_000L);
        Assertions.assertThat(treasury.balanceOf(Players.ALICE)).isZero();
        Assertions.assertThat(treasury.paidTo(CITY)).isEqualTo(30_000L);
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).isEqualTo(50_000L);
        Assertions.assertThat(notices.levied).containsExactly("Murder of Steve 80000 30000 50000");
    }

    @Test
    @DisplayName("the amount is written down before it is sent, and the debt before anything")
    void theAmountIsSavedBeforeItIsSent() {
        treasury.balance(Players.ALICE, 30_000L);

        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(store.history).extracting(FineDebt::pendingAttemptCents)
                .as("levied, then the amount about to be sent, then confirmed")
                .containsExactly(OptionalLong.empty(), OptionalLong.of(30_000L), OptionalLong.empty());
        Assertions.assertThat(treasury.transfers).hasSize(1);
        Assertions.assertThat(store.history.get(2).paidCents()).isEqualTo(30_000L);
    }

    @Test
    @DisplayName("money arriving later is collected, and the debt settles and leaves memory")
    void laterMoneySettlesTheDebt() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();
        treasury.balance(Players.ALICE, 100_000L);

        long taken = debts.collect(Players.ALICE).join();

        Assertions.assertThat(taken).isEqualTo(80_000L);
        Assertions.assertThat(treasury.balanceOf(Players.ALICE)).isEqualTo(20_000L);
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).isZero();
        Assertions.assertThat(debts.outstandingDebts(Players.ALICE)).isEmpty();
        Assertions.assertThat(store.saved(store.onlyDebt()).settled()).isTrue();
        Assertions.assertThat(notices.collected).containsExactly("80000 0");
    }

    @Test
    @DisplayName("the oldest debt is paid first, and collection stops where the balance runs out")
    void oldestFirstUntilTheBalanceRunsOut() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 50_000L, Players.named("first-jailing"), "Trespass").join();
        now += 60_000;
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 30_000L, Players.named("second-jailing"), "Assault").join();
        treasury.balance(Players.ALICE, 60_000L);

        debts.collect(Players.ALICE).join();

        List<FineDebt> left = debts.outstandingDebts(Players.ALICE);
        Assertions.assertThat(left).extracting(FineDebt::reason).containsExactly(Optional.of("Assault"));
        Assertions.assertThat(left.getFirst().paidCents()).isEqualTo(10_000L);
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).isEqualTo(20_000L);
    }

    @Test
    @DisplayName("every debt of every debtor is counted without copying them, and a settled one stops counting")
    void theOutstandingDebtCountAddsUpEveryDebtor() {
        Assertions.assertThat(debts.outstandingDebtCount()).isZero();
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 50_000L, Players.named("first-jailing"), "Trespass").join();
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 30_000L, Players.named("second-jailing"), "Assault").join();
        debts.levy(Players.BOB, Optional.of(CITY), "jail-a", 20_000L, Players.named("third-jailing"), "Theft").join();

        Assertions.assertThat(debts.outstandingDebtCount()).isEqualTo(3);
        Assertions.assertThat(debts.allOutstandingDebts()).hasSize(debts.outstandingDebtCount());

        treasury.balance(Players.BOB, 20_000L);
        debts.collect(Players.BOB).join();

        Assertions.assertThat(debts.outstandingDebtCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("two collections asked for at once run as one, so nothing is read or taken twice")
    void concurrentCollectionsCollapse() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();
        treasury.balance(Players.ALICE, 80_000L);
        treasury.holdBalanceReads = true;

        CompletableFuture<Long> first = debts.collect(Players.ALICE);
        CompletableFuture<Long> second = debts.collect(Players.ALICE);
        treasury.releaseBalanceReads();

        Assertions.assertThat(second).isSameAs(first);
        Assertions.assertThat(first.join()).isEqualTo(80_000L);
        Assertions.assertThat(treasury.transfers).hasSize(1);
    }

    @Test
    @DisplayName("forgiving settles every debt and moves no money")
    void forgivingMovesNoMoney() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 50_000L, Players.named("first-jailing"), "Trespass").join();
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 30_000L, Players.named("second-jailing"), "Assault").join();

        long forgiven = debts.forgive(Players.ALICE, "player:Chief");
        treasury.balance(Players.ALICE, 100_000L);
        debts.collect(Players.ALICE).join();

        Assertions.assertThat(forgiven).isEqualTo(80_000L);
        Assertions.assertThat(treasury.transfers).isEmpty();
        Assertions.assertThat(treasury.balanceOf(Players.ALICE)).isEqualTo(100_000L);
        Assertions.assertThat(store.rows.values()).allMatch(FineDebt::settled);
    }

    @Test
    @DisplayName("a refused transfer clears the pending amount and the next attempt gets a new key")
    void aRefusedTransferClearsThePendingAmount() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();
        treasury.balance(Players.ALICE, 20_000L);
        treasury.nextResult = FineCollectionService.Result.REFUSED;

        debts.collect(Players.ALICE).join();
        debts.collect(Players.ALICE).join();

        FineDebt debt = debts.outstandingDebts(Players.ALICE).getFirst();
        Assertions.assertThat(debt.pendingAttemptCents()).isEmpty();
        Assertions.assertThat(debt.paidCents()).isEqualTo(20_000L);
        Assertions.assertThat(treasury.transfers).extracting(Transfer::key).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("a pending amount a crash left is sent again as it was, under the same key")
    void aPendingAmountIsRetriedExactly() {
        FineDebt leftByCrash = new FineDebt(Players.named("debt"), Players.ALICE, CITY, Optional.of(Players.named("jailing")),
                Optional.of("Murder of Steve"), 80_000L, 10_000L, 0L, T0, OptionalLong.empty(), 3, OptionalLong.of(25_000L));
        store.rows.put(leftByCrash.debtUuid(), leftByCrash);
        debts.load().join();
        treasury.balance(Players.ALICE, 1_000_000L);

        debts.collect(Players.ALICE).join();

        Transfer retry = treasury.transfers.getFirst();
        Assertions.assertThat(retry.cents()).as("never a fresh amount worked out from the balance").isEqualTo(25_000L);
        Assertions.assertThat(retry.key()).isEqualTo(leftByCrash.attemptKey());
        Assertions.assertThat(treasury.balanceReads).as("the balance is not read for an attempt already sent").isZero();
    }

    @Test
    @DisplayName("a pending amount that cannot be confirmed is left alone rather than guessed at")
    void anUnconfirmedRetryIsLeftAlone() {
        FineDebt leftByCrash = new FineDebt(Players.named("debt"), Players.ALICE, CITY, Optional.of(Players.named("jailing")),
                Optional.of("Murder of Steve"), 80_000L, 10_000L, 0L, T0, OptionalLong.empty(), 3, OptionalLong.of(25_000L));
        store.rows.put(leftByCrash.debtUuid(), leftByCrash);
        debts.load().join();
        treasury.balance(Players.ALICE, 1_000_000L);
        treasury.nextResult = FineCollectionService.Result.REFUSED;

        debts.collect(Players.ALICE).join();
        debts.collect(Players.ALICE).join();

        Assertions.assertThat(treasury.transfers).hasSize(1);
        Assertions.assertThat(debts.outstandingDebts(Players.ALICE).getFirst().pendingAttemptCents())
                .as("still on the row, for staff to check").hasValue(25_000L);
    }

    @Test
    @DisplayName("a debt owed to a government with no account is skipped, and the next one is still collected")
    void aDebtWithNoGovernmentIsSkipped() {
        debts.levy(Players.ALICE, Optional.of(GONE), "jail-a", 50_000L, Players.named("first-jailing"), "Trespass").join();
        now += 60_000;
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 30_000L, Players.named("second-jailing"), "Assault").join();
        treasury.balance(Players.ALICE, 100_000L);

        debts.collect(Players.ALICE).join();
        debts.collect(Players.ALICE).join();

        Assertions.assertThat(treasury.paidTo(CITY)).isEqualTo(30_000L);
        Assertions.assertThat(treasury.transfers).filteredOn(transfer -> transfer.government().equals(GONE))
                .as("tried once, then left until a restart").hasSize(1);
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("a debt whose amount could not be saved is not sent")
    void anUnsavedAmountIsNotSent() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();
        treasury.balance(Players.ALICE, 80_000L);
        store.failSaves = true;

        debts.collect(Players.ALICE).join();

        Assertions.assertThat(treasury.transfers).isEmpty();
        Assertions.assertThat(treasury.balanceOf(Players.ALICE)).isEqualTo(80_000L);
    }

    @Test
    @DisplayName("a jail naming no government falls back to the configured one")
    void aJailWithNoGovernmentUsesTheDefault() {
        config = new FinesSettings(true, 30, CITY);
        treasury.balance(Players.ALICE, 80_000L);

        debts.levy(Players.ALICE, Optional.empty(), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(treasury.paidTo(CITY)).isEqualTo(80_000L);
    }

    @Test
    @DisplayName("with no government anywhere, nothing is levied rather than a debt nobody can be paid")
    void noGovernmentLeviesNothing() {
        debts.levy(Players.ALICE, Optional.empty(), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(store.rows).isEmpty();
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).isZero();
    }

    @Test
    @DisplayName("a blank default government is no default: a jail naming none levies nothing")
    void aBlankDefaultGovernmentLeviesNothing() {
        config = new FinesSettings(true, 30, "   ");
        treasury.balance(Players.ALICE, 80_000L);

        debts.levy(Players.ALICE, Optional.empty(), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(config.hasDefaultFineGovernment()).isFalse();
        Assertions.assertThat(store.rows).isEmpty();
        Assertions.assertThat(treasury.paidTo(CITY)).isZero();
    }

    @Test
    @DisplayName("with fines switched off nothing is levied, but what is owed is still collected")
    void finesOffLevyNothingButStillCollect() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 50_000L, Players.named("first-jailing"), "Trespass").join();
        config = new FinesSettings(false, 30, "");
        treasury.balance(Players.ALICE, 100_000L);

        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 30_000L, Players.named("second-jailing"), "Assault").join();
        debts.collect(Players.ALICE).join();

        Assertions.assertThat(store.rows).hasSize(1);
        Assertions.assertThat(treasury.paidTo(CITY)).isEqualTo(50_000L);
    }

    @Test
    @DisplayName("nothing is levied while the fines config has not loaded")
    void nothingIsLeviedBeforeTheConfigLoads() {
        FineDebts loading = new FineDebts(
                store,
                treasury,
                payouts,
                notices,
                events::add,
                () -> {
                    throw new IllegalStateException("FinesSettings is not initialized yet.");
                },
                player -> true,
                Runnable::run,
                () -> now,
                Loggers.quiet("FineDebtsTest"));
        treasury.balance(Players.ALICE, 100_000L);

        long taken = loading.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, Players.named("jailing"), "Murder of Steve").join();

        Assertions.assertThat(taken).isZero();
        Assertions.assertThat(store.rows).isEmpty();
        Assertions.assertThat(notices.levied).isEmpty();
        Assertions.assertThat(treasury.paidTo(CITY)).isZero();
    }

    @Test
    @DisplayName("nothing is levied for a fine of zero")
    void aZeroFineLeviesNothing() {
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 0L, Players.named("jailing"), "Loitering").join();

        Assertions.assertThat(store.rows).isEmpty();
        Assertions.assertThat(notices.levied).isEmpty();
    }

    @Test
    @DisplayName("without Treasury a fine is still levied and owed, so the charge form says it was filed")
    void withoutTreasuryAFineIsStillOwed() {
        FineDebts noTreasury = new FineDebts(store, new UnavailableFineCollection(), payouts, notices, events::add,
                () -> config, player -> true, Runnable::run, () -> now, Loggers.quiet("FineDebtsTest"));

        Assertions.assertThat(noTreasury.levies()).isTrue();
        noTreasury.levy(Players.ALICE, Optional.of(CITY), "jail-a", 25_000L, Players.named("jailing"), "Robbery").join();
        Assertions.assertThat(noTreasury.outstandingCents(Players.ALICE)).isEqualTo(25_000L);
        Assertions.assertThat(store.rows).hasSize(1);
    }

    @Test
    @DisplayName("with fines switched off nothing is levied, and the charge form is told so")
    void finesSwitchedOffLevyNothing() {
        config = new FinesSettings(false, 30, "");

        Assertions.assertThat(debts.levies()).isFalse();
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 25_000L, Players.named("jailing"), "Robbery").join();
        Assertions.assertThat(store.rows).isEmpty();
    }

    @Test
    @DisplayName("erasing a whole paid jailing refunds what was paid, from the government that got it")
    void erasingAPaidJailingRefundsIt() {
        UUID jailing = Players.named("jailing");
        treasury.balance(Players.ALICE, 80_000L);
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, jailing, "Murder of Steve").join();

        long refunded = debts.eraseShares(Players.ALICE, Map.of(jailing, FineDebts.WHOLE_DEBT), "Refund").join();

        Assertions.assertThat(refunded).isEqualTo(80_000L);
        Assertions.assertThat(payouts.paid).containsExactly(CITY + " " + Players.ALICE + " 800.0");
        Assertions.assertThat(store.saved(store.onlyDebt()).refundedCents()).isEqualTo(80_000L);
        Assertions.assertThat(notices.refunded).containsExactly("80000");
    }

    @Test
    @DisplayName("erasing part of a jailing cancels the unpaid part first and refunds nothing while it can")
    void erasingPartOfAJailingCancelsUnpaidFirst() {
        UUID jailing = Players.named("jailing");
        treasury.balance(Players.ALICE, 30_000L);
        debts.levy(Players.ALICE, Optional.of(CITY), "jail-a", 80_000L, jailing, "Murder of Steve, Trespass").join();

        long refunded = debts.eraseShares(Players.ALICE, Map.of(jailing, 50_000L), "Refund").join();

        Assertions.assertThat(refunded).isZero();
        Assertions.assertThat(payouts.paid).isEmpty();
        Assertions.assertThat(debts.outstandingCents(Players.ALICE)).as("the rest was already paid").isZero();
    }

    @Test
    @DisplayName("erasing one player's case never touches another player's fine from a jailing of the same id")
    void erasingIsScopedToTheDebtor() {
        UUID jailing = Players.named("jailing");
        debts.levy(Players.BOB, Optional.of(CITY), "jail-a", 40_000L, jailing, "Arson").join();

        debts.eraseShares(Players.ALICE, Map.of(jailing, FineDebts.WHOLE_DEBT), "Refund").join();

        Assertions.assertThat(debts.outstandingCents(Players.BOB)).isEqualTo(40_000L);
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
        public @NotNull CompletableFuture<Optional<String>> displayName(@NotNull String government) {
            return CompletableFuture.completedFuture(Optional.empty());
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
            Assertions.assertThat(rows).hasSize(1);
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
                    .filter(debt -> debt.jailChangeUuid().filter(jailChangeUuid::equals).isPresent()).toList());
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
        public void levied(@NotNull UUID debtor, @NotNull String reason, long fineCents, long takenCents, long owedCents) {
            levied.add(reason + " " + fineCents + " " + takenCents + " " + owedCents);
        }

        @Override
        public void levied(@NotNull UUID debtor, long fineCents, long takenCents, long owedCents) {
            levied.add("no reason " + fineCents + " " + takenCents + " " + owedCents);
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
