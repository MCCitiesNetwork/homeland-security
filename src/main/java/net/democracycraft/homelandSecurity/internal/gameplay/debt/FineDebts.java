package net.democracycraft.homelandSecurity.internal.gameplay.debt;

import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import net.democracycraft.homelandSecurity.internal.service.FineCollectionService.Result;
import net.democracycraft.homelandSecurity.api.service.PayoutService;
import net.democracycraft.homelandSecurity.api.service.PayoutService.PayoutResult;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.data.config.game.FinesConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.event.DebtCollectedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.FineLeviedEvent;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Fines levied at jailings, and collecting what was not paid.
 *
 * <h2>How money is taken</h2>
 * Treasury announces nothing when money arrives, so debts are collected by asking: when a fine is
 * levied, when the debtor logs in, every {@code collection-interval-seconds} while they are online,
 * and when they run {@code /debt pay}. Each collection reads their balance and moves the smaller of it
 * and what they owe. Oldest debt first, and it stops at the first debt the balance could not clear.
 *
 * <h2>Never twice</h2>
 * The amount of a collection is written down before it is sent, and sent with a key that names this
 * debt and this attempt. A crash between the two leaves the amount on the row; the next boot sends
 * exactly that amount again under exactly that key, and Treasury uses the key to refuse a duplicate.
 * A new amount is never worked out for an attempt already sent. If that retry fails too, nobody can
 * tell from here whether the first one went through, so the debt is left alone until a restart and
 * the console names it for staff.
 *
 * <h2>Threading</h2>
 * Every method is called on the main thread and every change to the state here is made on it: the
 * Treasury work runs on its own threads, and each result is handed back through {@code mainThread}
 * before it touches anything. Nothing needs to be concurrent.
 */
public final class FineDebts {

    private static final String LOG_TOPIC = "Fines";

    private static final Comparator<FineDebt> OLDEST_FIRST = Comparator.comparingLong(FineDebt::leviedAtEpochMs);

    /** Shares a caller cannot count: the whole debt goes. */
    public static final long WHOLE_DEBT = Long.MAX_VALUE;

    private final @NotNull FineDebtStore store;
    private final @NotNull FineCollectionService collection;
    private final @NotNull PayoutService payouts;
    private final @NotNull FineNotices notices;
    private final @NotNull EventPublisher events;
    private final @NotNull Supplier<FinesConfig> config;
    private final @NotNull Predicate<UUID> online;
    private final @NotNull Executor mainThread;
    private final @NotNull LongSupplier clock;
    private final @NotNull ComponentLogger logger;

    /** Debts with something still to collect, per debtor. The only copy anything reads. */
    private final Map<UUID, List<FineDebt>> open = new HashMap<>();

    /** The collection running for each debtor, so two cannot run at once. */
    private final Map<UUID, CompletableFuture<Long>> inFlight = new HashMap<>();

    /** Debts left alone until a restart, each already named once in the console. */
    private final Set<UUID> stuck = new HashSet<>();

    private long lastSweepAtEpochMs;

    public FineDebts(
            @NotNull FineDebtStore store,
            @NotNull FineCollectionService collection,
            @NotNull PayoutService payouts,
            @NotNull FineNotices notices,
            @NotNull EventPublisher events,
            @NotNull Supplier<FinesConfig> config,
            @NotNull Predicate<UUID> online,
            @NotNull Executor mainThread,
            @NotNull LongSupplier clock,
            @NotNull ComponentLogger logger
    ) {
        this.store = Objects.requireNonNull(store, "store");
        this.collection = Objects.requireNonNull(collection, "collection");
        this.payouts = Objects.requireNonNull(payouts, "payouts");
        this.notices = Objects.requireNonNull(notices, "notices");
        this.events = Objects.requireNonNull(events, "events");
        this.config = Objects.requireNonNull(config, "config");
        this.online = Objects.requireNonNull(online, "online");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Loads every debt with something still to collect.
     * <p>
     * A debt levied while this runs is kept as it is in memory: the copy here is never older than the
     * row, so the row does not replace it.
     *
     * @return completes once the debts are held
     */
    public @NotNull CompletableFuture<Void> load() {
        CompletableFuture<Void> loaded = new CompletableFuture<>();
        store.loadUnsettled().whenCompleteAsync((debts, failure) -> {
            if (failure != null) {
                StyledLog.error(logger, LOG_TOPIC, "Could not load the fines players owe; none will be collected "
                        + "until the next restart. Cause: " + failure.getMessage());
                loaded.completeExceptionally(failure);
                return;
            }
            for (FineDebt debt : debts) {
                List<FineDebt> held = open.computeIfAbsent(debt.debtor(), ignored -> new ArrayList<>());
                if (find(debt.debtor(), debt.debtUuid()) == null) {
                    held.add(debt);
                }
            }
            open.values().forEach(held -> held.sort(OLDEST_FIRST));
            loaded.complete(null);
        }, mainThread);
        return loaded;
    }

    /**
     * Levies the fines of the charges a jailing answered for, and takes what the debtor's balance
     * holds straight away.
     * <p>
     * Never a precondition for the jailing, which has already happened: a fine that cannot be levied
     * is a line in the console, not a failed arrest. When neither the jail nor fines-config.yml names
     * a government nothing is levied at all, because a debt nobody can be paid is worse than none.
     *
     * @param debtor         who is fined
     * @param jailGovernment what the jail's region names as its government, if anything
     * @param jail           the jail, for the console
     * @param fineCents      the fine; zero or less levies nothing
     * @param jailChangeUuid the JAIL or RECAPTURE entry levying it
     * @param reason         what the fine is for, as the debtor reads it: the fined charges' reasons, or the jailing's when they have none
     * @return what was taken straight away
     */
    public @NotNull CompletableFuture<Long> levy(
            @NotNull UUID debtor,
            @NotNull Optional<String> jailGovernment,
            @NotNull String jail,
            long fineCents,
            @Nullable UUID jailChangeUuid,
            @Nullable String reason
    ) {
        FinesConfig fines = finesConfig();
        if (fineCents <= 0L || fines == null || !fines.enabled()) {
            return CompletableFuture.completedFuture(0L);
        }
        String government = jailGovernment.orElse(fines.defaultFineGovernment());
        if (government == null) {
            StyledLog.warn(logger, LOG_TOPIC, "A fine of " + fineCents + " cents on " + debtor
                    + " was not levied: jail '" + jail + "' names no government. Give its region the "
                    + "government-account flag, or set default-fine-government in fines-config.yml.");
            return CompletableFuture.completedFuture(0L);
        }

        FineDebt debt = FineDebt.levied(debtor, government, jailChangeUuid, reason, fineCents, clock.getAsLong());
        hold(debt);

        CompletableFuture<Long> taken = new CompletableFuture<>();
        // Saved before anything is taken: a collection that finds nothing to take writes nothing, and
        // the debt would then live only in memory until the server stopped.
        store.save(debt).whenCompleteAsync((saved, failure) -> {
            if (failure != null) {
                logSaveFailure(debt, failure);
            }
            collectQuietly(debtor).whenCompleteAsync((cents, collectFailure) -> {
                long took = collectFailure == null && cents != null ? cents : 0L;
                long owed = outstandingCents(debtor);
                notices.levied(debtor, reason, fineCents, took, owed);
                events.publish(new FineLeviedEvent(debtor, fineCents, took, owed, reason));
                taken.complete(took);
            }, mainThread);
        }, mainThread);
        return taken;
    }

    /**
     * Takes what the debtor's balance holds toward what they owe, and tells them if anything was.
     *
     * @param debtor who owes
     * @return what was taken; zero when they owe nothing or their balance is empty
     */
    public @NotNull CompletableFuture<Long> collect(@NotNull UUID debtor) {
        CompletableFuture<Long> collected = collectQuietly(debtor);
        collected.whenCompleteAsync((cents, failure) -> {
            if (failure == null && cents != null && cents > 0L) {
                long owed = outstandingCents(debtor);
                notices.collected(debtor, cents, owed);
                events.publish(new DebtCollectedEvent(debtor, cents, owed));
            }
        }, mainThread);
        return collected;
    }

    /**
     * Collects from every online debtor once {@code collection-interval-seconds} has passed since
     * the last time. Called every second; most calls do nothing.
     */
    public void tick() {
        long now = clock.getAsLong();
        long intervalMs = TimeUnit.SECONDS.toMillis(collectionIntervalSeconds());
        if (now - lastSweepAtEpochMs < intervalMs) {
            return;
        }
        lastSweepAtEpochMs = now;

        // Over a copy, because collect() is allowed to settle a debt and drop its debtor from `open`
        // before it returns. In production every change waits for a later main-thread task, but an
        // executor that runs inline, as the tests' does, would make this loop throw.
        for (UUID debtor : List.copyOf(open.keySet())) {
            if (online.test(debtor)) {
                collect(debtor);
            }
        }
    }

    /**
     * Everything a player still owes.
     *
     * @param debtor who
     * @return the cents owed, zero when nothing is
     */
    public long outstandingCents(@NotNull UUID debtor) {
        long owed = 0L;
        for (FineDebt debt : open.getOrDefault(debtor, List.of())) {
            owed += debt.remainingCents();
        }
        return owed;
    }

    /**
     * What a player still owes, fine by fine.
     *
     * @param debtor who
     * @return their unsettled debts, oldest first
     */
    public @NotNull List<FineDebt> outstandingDebts(@NotNull UUID debtor) {
        return List.copyOf(open.getOrDefault(debtor, List.of()));
    }

    /**
     * Every debt with something still to collect, for staff.
     *
     * @return every unsettled debt of every debtor, in no set order
     */
    public @NotNull List<FineDebt> allOutstandingDebts() {
        List<FineDebt> all = new ArrayList<>();
        open.values().forEach(all::addAll);
        return Collections.unmodifiableList(all);
    }

    /** How many debts of every debtor still have something to collect. Counts without copying them. */
    public int outstandingDebtCount() {
        int count = 0;
        for (List<FineDebt> debts : open.values()) {
            count += debts.size();
        }
        return count;
    }

    /**
     * Settles everything a player owes without collecting the rest.
     *
     * @param debtor who
     * @param actor  who forgave it, for the console
     * @return the cents forgiven
     */
    public long forgive(@NotNull UUID debtor, @NotNull String actor) {
        List<FineDebt> debts = open.remove(debtor);
        if (debts == null) {
            return 0L;
        }

        long forgiven = 0L;
        long now = clock.getAsLong();
        for (FineDebt debt : debts) {
            forgiven += debt.remainingCents();
            persist(debt.forgiven(now));
        }
        StyledLog.info(logger, LOG_TOPIC, actor + " forgave " + forgiven + " cents of fines owed by " + debtor + ".");
        return forgiven;
    }

    /**
     * Takes fines back because the case they were for was erased.
     * <p>
     * Every debt the named jailings levied is found, settled ones too, since money already collected
     * toward them is what gets paid back. What is still unpaid is cancelled first and only the
     * over-collected part is refunded, by the government that received it.
     *
     * @param debtor           whose fines
     * @param sharesByJailing  per JAIL or RECAPTURE entry, the cents of its fine to take back, or
     *                         {@link #WHOLE_DEBT} when the whole jailing was erased
     * @param refundLedgerText what the government's ledger shows for a refund
     * @return the cents asked to be refunded; a refund Treasury refuses is named in the console
     */
    public @NotNull CompletableFuture<Long> eraseShares(
            @NotNull UUID debtor,
            @NotNull Map<UUID, Long> sharesByJailing,
            @NotNull String refundLedgerText
    ) {
        if (sharesByJailing.isEmpty()) {
            return CompletableFuture.completedFuture(0L);
        }

        List<CompletableFuture<List<FineDebt>>> lookups = new ArrayList<>();
        for (UUID jailing : sharesByJailing.keySet()) {
            lookups.add(store.loadByJailing(jailing));
        }

        CompletableFuture<Long> refunded = new CompletableFuture<>();
        CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))
                .whenCompleteAsync((ignored, failure) -> {
                    if (failure != null) {
                        StyledLog.error(logger, LOG_TOPIC, "Could not look up the fines of " + debtor
                                + " to cancel for an erased case; they are still owed. Cause: " + failure.getMessage());
                        refunded.complete(0L);
                        return;
                    }
                    long total = 0L;
                    for (CompletableFuture<List<FineDebt>> lookup : lookups) {
                        for (FineDebt stored : lookup.join()) {
                            if (!stored.debtor().equals(debtor)) {
                                continue;
                            }
                            Long share = sharesByJailing.get(stored.jailChangeUuid());
                            if (share != null) {
                                total += erase(stored, share, refundLedgerText);
                            }
                        }
                    }
                    refunded.complete(total);
                }, mainThread);
        return refunded;
    }

    private long erase(@NotNull FineDebt stored, long share, @NotNull String refundLedgerText) {
        // The copy held here is newer than the row whenever there is one.
        FineDebt current = Objects.requireNonNullElse(find(stored.debtor(), stored.debtUuid()), stored);
        FineDebt.Erased erased = current.eraseShare(share, clock.getAsLong());
        persist(erased.debt());

        long refund = erased.refundCents();
        if (refund <= 0L) {
            return 0L;
        }

        UUID debtor = current.debtor();
        payouts.pay(current.government(), debtor, Cents.toAmount(refund).doubleValue(), refundLedgerText)
                .whenCompleteAsync((result, failure) -> {
                    if (failure == null && result == PayoutResult.SUCCESS) {
                        FineDebt latest = Objects.requireNonNullElse(find(current.debtor(), current.debtUuid()), erased.debt());
                        persist(latest.withRefund(refund));
                        notices.refunded(debtor, refund);
                        return;
                    }
                    StyledLog.warn(logger, LOG_TOPIC, "Could not refund " + refund + " cents of fines to " + debtor
                            + " from government '" + current.government() + "' for an erased case ("
                            + (failure != null ? failure.getMessage() : result) + "). Pay it back by hand.");
                }, mainThread);
        return refund;
    }

    private @NotNull CompletableFuture<Long> collectQuietly(@NotNull UUID debtor) {
        CompletableFuture<Long> running = inFlight.get(debtor);
        if (running != null) {
            return running;
        }
        if (!collection.isAvailable() || outstandingCents(debtor) <= 0L) {
            return CompletableFuture.completedFuture(0L);
        }

        CompletableFuture<Long> run = new CompletableFuture<>();
        inFlight.put(debtor, run);
        run.whenCompleteAsync((cents, failure) -> inFlight.remove(debtor, run), mainThread);
        collectFrom(debtor, 0L, run);
        return run;
    }

    /** Collects toward the debtor's oldest debt, and on to the next while each one clears. */
    private void collectFrom(@NotNull UUID debtor, long soFar, @NotNull CompletableFuture<Long> run) {
        FineDebt debt = nextCollectable(debtor);
        if (debt == null) {
            run.complete(soFar);
            return;
        }

        Long pending = debt.pendingAttemptCents();
        if (pending != null) {
            // Sent before a crash and never confirmed: the same amount under the same key, never a
            // fresh amount, or Treasury could not tell it from a second payment.
            send(debt, pending, soFar, run, true);
            return;
        }

        collection.amountToTake(debtor, debt.remainingCents())
                .whenCompleteAsync((amount, failure) -> {
                    long take = failure == null && amount != null ? amount : 0L;
                    FineDebt current = find(debt.debtor(), debt.debtUuid());
                    if (current == null || current.settled()) {
                        // Forgiven or erased while the balance was being read.
                        collectFrom(debtor, soFar, run);
                        return;
                    }
                    take = Math.min(take, current.remainingCents());
                    if (take <= 0L) {
                        run.complete(soFar);
                        return;
                    }

                    FineDebt written = current.withPending(take);
                    replace(written);
                    long toSend = take;
                    store.save(written).whenCompleteAsync((saved, saveFailure) -> {
                        if (saveFailure != null) {
                            // Nothing was sent, so nothing can have been taken. Try again next time.
                            logSaveFailure(written, saveFailure);
                            FineDebt latest = find(written.debtor(), written.debtUuid());
                            if (latest != null) {
                                replace(latest.withFailedAttempt());
                            }
                            run.complete(soFar);
                            return;
                        }
                        send(written, toSend, soFar, run, false);
                    }, mainThread);
                }, mainThread);
    }

    private void send(
            @NotNull FineDebt debt,
            long cents,
            long soFar,
            @NotNull CompletableFuture<Long> run,
            boolean retryingAfterCrash
    ) {
        collection.transfer(debt.debtor(), debt.government(), cents, ledgerText(debt), debt.attemptKey())
                .whenCompleteAsync((result, failure) -> {
                    Result outcome = failure != null || result == null ? Result.REFUSED : result;
                    FineDebt current = Objects.requireNonNullElse(find(debt.debtor(), debt.debtUuid()), debt);

                    if (outcome == Result.COLLECTED) {
                        FineDebt paid = current.withPayment(cents, clock.getAsLong());
                        persist(paid);
                        if (paid.settled()) {
                            collectFrom(debt.debtor(), soFar + cents, run);
                        } else {
                            run.complete(soFar + cents);
                        }
                        return;
                    }

                    if (retryingAfterCrash) {
                        // The key may have been refused because the first send went through, or it
                        // may not have. Guessing either way could take the money twice or never.
                        leaveStuck(current, "A collection of " + cents + " cents from " + debt.debtor()
                                + " toward fine " + debt.debtUuid() + " was sent before a restart and could not be "
                                + "confirmed (" + outcome + "). It is not collected again until a restart. Check the "
                                + "government's Treasury ledger for it, then forgive the fine or let it retry.");
                        run.complete(soFar);
                        return;
                    }

                    persist(current.withFailedAttempt());
                    if (outcome == Result.NO_GOVERNMENT) {
                        leaveStuck(current, "Fine " + debt.debtUuid() + " owed by " + debt.debtor()
                                + " is owed to government '" + debt.government() + "', which has no Treasury "
                                + "account. It is not collected until a restart. Fix the jail's government-account "
                                + "flag and restart, or forgive the fine.");
                        // The next debt may be owed to a government that does exist.
                        collectFrom(debt.debtor(), soFar, run);
                        return;
                    }
                    run.complete(soFar);
                }, mainThread);
    }

    private @Nullable FineDebt nextCollectable(@NotNull UUID debtor) {
        for (FineDebt debt : open.getOrDefault(debtor, List.of())) {
            // Only unsettled debts are held, and a settled one owes nothing, so this is the whole test.
            if (debt.remainingCents() > 0L && !stuck.contains(debt.debtUuid())) {
                return debt;
            }
        }
        return null;
    }

    private void leaveStuck(@NotNull FineDebt debt, @NotNull String warning) {
        if (stuck.add(debt.debtUuid())) {
            StyledLog.warn(logger, LOG_TOPIC, warning);
        }
    }

    /** Keeps the new value and saves it. A settled debt leaves memory; its row stays as the record. */
    private void persist(@NotNull FineDebt debt) {
        replace(debt);
        store.save(debt).whenComplete((saved, failure) -> {
            if (failure != null) {
                mainThread.execute(() -> logSaveFailure(debt, failure));
            }
        });
    }

    /** Holds a new debt. The newest levy goes last, which keeps each list oldest first. */
    private void hold(@NotNull FineDebt debt) {
        open.computeIfAbsent(debt.debtor(), ignored -> new ArrayList<>()).add(debt);
    }

    /** Puts a debt's new value where its old one was. A settled debt leaves memory. */
    private void replace(@NotNull FineDebt debt) {
        List<FineDebt> debts = open.get(debt.debtor());
        if (debts == null) {
            return; // forgiven while its collection was in flight
        }
        for (int i = 0; i < debts.size(); i++) {
            if (debts.get(i).debtUuid().equals(debt.debtUuid())) {
                if (debt.settled()) {
                    debts.remove(i);
                } else {
                    debts.set(i, debt);
                }
                break;
            }
        }
        if (debts.isEmpty()) {
            open.remove(debt.debtor());
        }
    }

    private @Nullable FineDebt find(@NotNull UUID debtor, @NotNull UUID debtUuid) {
        for (FineDebt debt : open.getOrDefault(debtor, List.of())) {
            if (debt.debtUuid().equals(debtUuid)) {
                return debt;
            }
        }
        return null;
    }

    private static @NotNull String ledgerText(@NotNull FineDebt debt) {
        String reason = debt.reason();
        return reason == null || reason.isBlank() ? "Fine" : "Fine: " + reason;
    }

    private int collectionIntervalSeconds() {
        FinesConfig fines = finesConfig();
        return fines == null ? FinesConfig.MINIMUM_COLLECTION_INTERVAL_SECONDS : fines.collectionIntervalSeconds();
    }

    private @Nullable FinesConfig finesConfig() {
        try {
            return config.get();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    private void logSaveFailure(@NotNull FineDebt debt, @NotNull Throwable failure) {
        StyledLog.error(logger, LOG_TOPIC, "Could not save fine " + debt.debtUuid() + " owed by " + debt.debtor()
                + "; it is kept in memory and saved again on its next change. Cause: " + failure.getMessage());
    }
}
