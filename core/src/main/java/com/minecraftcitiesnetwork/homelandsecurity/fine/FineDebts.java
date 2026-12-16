package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.fine.FineCollectionService.Result;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService.PayoutResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Logger;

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

    private static final @NotNull String LOG_TOPIC = "Fines";

    private static final @NotNull Comparator<FineDebt> OLDEST_FIRST = Comparator.comparingLong(FineDebt::leviedAtEpochMs);

    /** Shares a caller cannot count: the whole debt goes. */
    public static final long WHOLE_DEBT = Long.MAX_VALUE;

    private final @NotNull FineDebtStore store;
    private final @NotNull FineCollectionService collection;
    private final @NotNull PayoutService payouts;
    private final @NotNull FineNotices notices;
    private final @NotNull EventPublisher events;
    private final @NotNull Supplier<FinesSettings> config;
    private final @NotNull Predicate<UUID> online;
    private final @NotNull Executor mainThread;
    private final @NotNull LongSupplier clock;
    private final @NotNull Logger logger;

    /** Debts with something still to collect, per debtor. The only copy anything reads. */
    private final @NotNull Map<UUID, List<FineDebt>> open = new HashMap<>();

    /** The collection running for each debtor, so two cannot run at once. */
    private final @NotNull Map<UUID, CompletableFuture<Long>> inFlight = new HashMap<>();

    /** Debts left alone until a restart, each already named once in the console. */
    private final @NotNull Set<UUID> stuck = new HashSet<>();

    private long lastSweepAtEpochMs;

    public FineDebts(
            @NotNull FineDebtStore store,
            @NotNull FineCollectionService collection,
            @NotNull PayoutService payouts,
            @NotNull FineNotices notices,
            @NotNull EventPublisher events,
            @NotNull Supplier<FinesSettings> config,
            @NotNull Predicate<UUID> online,
            @NotNull Executor mainThread,
            @NotNull LongSupplier clock,
            @NotNull Logger logger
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
                StyledLog.error(logger, LOG_TOPIC, "Could not load the fines players owe; none will be collected until the next restart", failure);
                loaded.completeExceptionally(failure);
                return;
            }
            for (FineDebt debt : debts) {
                List<FineDebt> held = open.computeIfAbsent(debt.debtor(), ignored -> new ArrayList<>());
                if (find(debt.debtor(), debt.debtUuid()).isEmpty()) {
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
            @NotNull UUID jailChangeUuid,
            @NotNull String reason
    ) {
        return levied(debtor, jailGovernment, jail, fineCents,
                government -> FineDebt.levied(debtor, government, jailChangeUuid, reason, fineCents, clock.getAsLong()),
                (took, owed) -> {
                    notices.levied(debtor, reason, fineCents, took, owed);
                    events.publish(new FineLeviedEvent(debtor, fineCents, took, owed, reason));
                });
    }

    /**
     * Levies a fine nothing says a reason for. Otherwise as the form with a reason.
     *
     * @return what was taken straight away
     */
    public @NotNull CompletableFuture<Long> levy(
            @NotNull UUID debtor,
            @NotNull Optional<String> jailGovernment,
            @NotNull String jail,
            long fineCents,
            @NotNull UUID jailChangeUuid
    ) {
        return levied(debtor, jailGovernment, jail, fineCents,
                government -> FineDebt.levied(debtor, government, jailChangeUuid, fineCents, clock.getAsLong()),
                (took, owed) -> {
                    notices.levied(debtor, fineCents, took, owed);
                    events.publish(new FineLeviedEvent(debtor, fineCents, took, owed));
                });
    }

    /** What a levy tells the debtor and announces once the fine has been saved and collected from. */
    private interface Announcement {

        void made(long takenCents, long owedCents);
    }

    private @NotNull CompletableFuture<Long> levied(
            @NotNull UUID debtor,
            @NotNull Optional<String> jailGovernment,
            @NotNull String jail,
            long fineCents,
            @NotNull Function<String, FineDebt> levying,
            @NotNull Announcement announcement
    ) {
        Optional<FinesSettings> running = running();
        if (fineCents <= 0L || running.isEmpty()) {
            return CompletableFuture.completedFuture(0L);
        }
        FinesSettings fines = running.orElseThrow();
        Optional<String> government = jailGovernment.or(
                () -> Optional.of(fines.defaultFineGovernment()).filter(_ -> fines.hasDefaultFineGovernment()));
        if (government.isEmpty()) {
            StyledLog.warn(logger, LOG_TOPIC, "A fine of " + fineCents + " cents on " + debtor
                    + " was not levied: jail '" + jail + "' names no government. Give its region the "
                    + "government-account flag, or set default-fine-government in fines-config.yml.");
            return CompletableFuture.completedFuture(0L);
        }

        FineDebt debt = levying.apply(government.orElseThrow());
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
                announcement.made(took, owed);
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

        List<Lookup> lookups = new ArrayList<>();
        for (Map.Entry<UUID, Long> share : sharesByJailing.entrySet()) {
            lookups.add(new Lookup(share.getKey(), share.getValue(), store.loadByJailing(share.getKey())));
        }

        CompletableFuture<Long> refunded = new CompletableFuture<>();
        CompletableFuture.allOf(lookups.stream().map(Lookup::rows).toArray(CompletableFuture<?>[]::new))
                .whenCompleteAsync((ignored, failure) -> {
                    if (failure != null) {
                        StyledLog.error(logger, LOG_TOPIC, "Could not look up the fines of " + debtor
                                + " to cancel for an erased case; they are still owed", failure);
                        refunded.complete(0L);
                        return;
                    }
                    long total = 0L;
                    for (Lookup lookup : lookups) {
                        total += eraseRows(lookup, debtor, refundLedgerText);
                    }
                    refunded.complete(total);
                }, mainThread);
        return refunded;
    }

    /** One jailing's fine to take back, and the stored debts the store answered for it. */
    private record Lookup(@NotNull UUID jailing, long share, @NotNull CompletableFuture<List<FineDebt>> rows) {
    }

    private long eraseRows(@NotNull Lookup lookup, @NotNull UUID debtor, @NotNull String refundLedgerText) {
        return lookup.rows().join().stream()
                .filter(stored -> stored.debtor().equals(debtor)
                        && stored.jailChangeUuid().filter(lookup.jailing()::equals).isPresent())
                .mapToLong(stored -> erase(stored, lookup.share(), refundLedgerText))
                .sum();
    }

    private long erase(@NotNull FineDebt stored, long share, @NotNull String refundLedgerText) {
        // The copy held here is newer than the row whenever there is one.
        FineDebt current = find(stored.debtor(), stored.debtUuid()).orElse(stored);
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
                        FineDebt latest = find(current.debtor(), current.debtUuid()).orElse(erased.debt());
                        persist(latest.withRefund(refund));
                        notices.refunded(debtor, refund);
                        return;
                    }
                    String message = "Could not refund " + refund + " cents of fines to " + debtor
                            + " from government '" + current.government() + "' for an erased case. Pay it back by hand.";
                    if (failure != null) {
                        StyledLog.warn(logger, LOG_TOPIC, message, failure);
                    } else {
                        StyledLog.warn(logger, LOG_TOPIC, message + " The payout answered " + result + ".");
                    }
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
        Optional<FineDebt> next = nextCollectable(debtor);
        if (next.isEmpty()) {
            run.complete(soFar);
            return;
        }
        FineDebt debt = next.orElseThrow();

        OptionalLong pending = debt.pendingAttemptCents();
        if (pending.isPresent()) {
            // Sent before a crash and never confirmed: the same amount under the same key, never a
            // fresh amount, or Treasury could not tell it from a second payment.
            send(debt, pending.getAsLong(), soFar, run, true);
            return;
        }

        collection.amountToTake(debtor, debt.remainingCents())
                .whenCompleteAsync((amount, failure) -> {
                    long take = failure == null && amount != null ? amount : 0L;
                    Optional<FineDebt> held = find(debt.debtor(), debt.debtUuid()).filter(found -> !found.settled());
                    if (held.isEmpty()) {
                        // Forgiven or erased while the balance was being read.
                        collectFrom(debtor, soFar, run);
                        return;
                    }
                    FineDebt current = held.orElseThrow();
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
                            find(written.debtor(), written.debtUuid()).ifPresent(latest -> replace(latest.withFailedAttempt()));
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
                    FineDebt current = find(debt.debtor(), debt.debtUuid()).orElse(debt);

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

    private @NotNull Optional<FineDebt> nextCollectable(@NotNull UUID debtor) {
        // Only unsettled debts are held, and a settled one owes nothing, so this is the whole test.
        return open.getOrDefault(debtor, List.of()).stream()
                .filter(debt -> debt.remainingCents() > 0L && !stuck.contains(debt.debtUuid()))
                .findFirst();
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

    private @NotNull Optional<FineDebt> find(@NotNull UUID debtor, @NotNull UUID debtUuid) {
        return open.getOrDefault(debtor, List.of()).stream()
                .filter(debt -> debt.debtUuid().equals(debtUuid))
                .findFirst();
    }

    private static @NotNull String ledgerText(@NotNull FineDebt debt) {
        return debt.reason().filter(reason -> !reason.isBlank()).map(reason -> "Fine: " + reason).orElse("Fine");
    }

    private int collectionIntervalSeconds() {
        return finesConfig().map(FinesSettings::collectionIntervalSeconds).orElse(FinesSettings.MINIMUM_COLLECTION_INTERVAL_SECONDS);
    }

    /**
     * Whether a jailing now would levy a fine: fines are switched on. Asked by the form an officer
     * types a fine into, so a fine no jailing will levy is not typed in silence. Treasury is not
     * asked: without it a fine is still levied and owed, and collected once Treasury runs. Whether
     * a government is owed it is decided by the jail, which the form does not know.
     */
    public boolean levies() {
        return running().isPresent();
    }

    /** The settings while fines are switched on: the one rule {@link #levied} and {@link #levies} share. */
    private @NotNull Optional<FinesSettings> running() {
        return finesConfig().filter(FinesSettings::enabled);
    }

    private @NotNull Optional<FinesSettings> finesConfig() {
        try {
            return Optional.of(config.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    private void logSaveFailure(@NotNull FineDebt debt, @NotNull Throwable failure) {
        StyledLog.error(logger, LOG_TOPIC, "Could not save fine " + debt.debtUuid() + " owed by " + debt.debtor()
                + "; it is kept in memory and saved again on its next change", failure);
    }
}
