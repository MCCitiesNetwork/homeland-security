package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.ChargeVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseTeardown;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.util.database.repo.RecordVoidStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Voids a case or a charge, and acts on a void under review: clears its records again, reinstates
 * it, marks it upheld, or deletes the voided case.
 * <p>
 * A void runs in this order. It re-checks, works out the eraser's preview and the snapshot from it,
 * and writes the void and its charges in one transaction. Only then, for a case, it unloads the case
 * and tears its scene down; it runs the eraser, marks the void's records erased, and announces it.
 * The void row goes first because it is the only record of what is about to be taken. A failed
 * write stops before anything has changed. A failed erase leaves the void standing with its records
 * not cleared, for {@link #clearRecords} to run again.
 * <p>
 * Every refusal fails the future with a {@link VoidRefusedException}, before anything changes.
 * Every future completes on the main thread; database work runs on the database's own executor.
 * One voider action runs at a time, whatever it is on: a second one is refused while the first is
 * still running. Voids are rare, and two on different targets can still touch the same records.
 */
public final class RecordVoider {

    /**
     * What a void, or a clear of its records, came to.
     *
     * @param recordVoid   the void as it stands now
     * @param outcome      what the eraser took off. Null only when the eraser failed, so a result
     *                     whose {@code eraseFailure} is null always carries one
     * @param eraseFailure why the void's records are not marked cleared, or null when they are. The
     *                     eraser failing, or marking the void after it ran
     */
    public record Result(@NotNull RecordVoid recordVoid, @Nullable CaseRecordEraser.Outcome outcome,
            @Nullable Throwable eraseFailure) {
    }

    private final @NotNull RecordVoidStore store;
    private final @NotNull RecordVoids voids;
    private final @NotNull InvestigationManagerImp investigations;
    private final @NotNull MurderInvestigationPersistenceService persistence;
    private final @NotNull PlayerRecordManager records;
    private final @NotNull CaseTeardown teardown;
    private final @NotNull CaseRecordEraser eraser;
    private final @NotNull EventPublisher events;
    private final @NotNull Executor mainThread;
    private final @NotNull LongSupplier clock;
    private final @NotNull ComponentLogger logger;

    /** Whether an action is running. Main thread only. */
    private boolean busy;

    /**
     * @param mainThread runs a task on the main thread
     * @param clock      the time a void is made, in epoch milliseconds
     */
    public RecordVoider(
            @NotNull RecordVoidStore store,
            @NotNull RecordVoids voids,
            @NotNull InvestigationManagerImp investigations,
            @NotNull MurderInvestigationPersistenceService persistence,
            @NotNull PlayerRecordManager records,
            @NotNull CaseTeardown teardown,
            @NotNull CaseRecordEraser eraser,
            @NotNull EventPublisher events,
            @NotNull Executor mainThread,
            @NotNull LongSupplier clock,
            @NotNull ComponentLogger logger
    ) {
        this.store = Objects.requireNonNull(store, "store");
        this.voids = Objects.requireNonNull(voids, "voids");
        this.investigations = Objects.requireNonNull(investigations, "investigations");
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.records = Objects.requireNonNull(records, "records");
        this.teardown = Objects.requireNonNull(teardown, "teardown");
        this.eraser = Objects.requireNonNull(eraser, "eraser");
        this.events = Objects.requireNonNull(events, "events");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Why this case may not be voided now, or empty when it may: it is voided already, or it is not
     * the copy in play. The case screen asks this to show its button. Main thread.
     */
    public @NotNull Optional<VoidRefusal> caseRefusal(@NotNull MurderInvestigation investigation) {
        return VoidRules.caseRefusal(investigations.isLive(investigation),
                voids.isCaseVoided(investigation.getUniqueIdentifier()));
    }

    /**
     * What voiding the case would take off, for its confirmation. Reads the records off the main
     * thread and completes on it.
     */
    public @NotNull CompletableFuture<CaseRecordEraser.Preview> previewCase(
            @NotNull MurderInvestigation investigation) {
        return eraser.preview(investigation);
    }

    /**
     * What voiding one charge would take off, or empty when there is nothing: the charge is gone or
     * has nothing left on the record. Main thread.
     */
    public @NotNull Optional<CaseRecordEraser.Preview> previewCharge(@NotNull CriminalRecord record,
            @NotNull UUID chargeUuid) {
        CaseRecordEraser.Preview preview = eraser.previewCharge(record, chargeUuid);
        return VoidRules.chargeIn(preview, chargeUuid).map(_ -> preview);
    }

    /** Every void, in no order, for the Voided list. Main thread. */
    public @NotNull Collection<RecordVoid> all() {
        return voids.all();
    }

    /** How many voids nobody has marked upheld. Main thread. */
    public int toReviewCount() {
        return voids.toReviewCount();
    }

    /** The void as it stands now, or empty when it is gone. Main thread. */
    public @NotNull Optional<RecordVoid> find(@NotNull UUID voidUuid) {
        return voids.find(voidUuid);
    }

    /** Whether the case has been voided whole. Main thread. */
    public boolean isCaseVoided(@NotNull UUID caseId) {
        return voids.isCaseVoided(caseId);
    }

    /** The wanted entries the void took off, as its snapshot holds them. Completes on the main thread. */
    public @NotNull CompletableFuture<List<VoidedCharge>> charges(@NotNull UUID voidUuid) {
        return onMain(store.charges(voidUuid));
    }

    /** Voids a whole case: everything it put on anybody's record, and the case leaves gameplay. */
    public @NotNull CompletableFuture<Result> voidCase(@NotNull Player by, @NotNull MurderInvestigation investigation,
            @NotNull String reason) {
        UUID caseId = investigation.getUniqueIdentifier();
        UUID voidedBy = by.getUniqueId();
        return guarded(() -> {
            refuseCase(investigation, reason);
            return eraser.preview(investigation).thenCompose(preview -> {
                // The preview took a database round trip; the case can have gone meanwhile.
                refuseCase(investigation, reason);
                VoidSnapshot snapshot = VoidSnapshot.of(UUID.randomUUID(), VoidKind.CASE, caseId,
                        clock.getAsLong(), voidedBy, reason.trim(), preview);
                return onMain(store.write(snapshot)).thenCompose(_ -> {
                    RecordVoid written = snapshot.header();
                    voids.put(written);
                    investigations.unloadInvestigation(investigation);
                    teardown.tearDown(investigation);
                    return finish(written, eraser.erase(investigation),
                            new CaseVoidedEvent(caseId, voidedBy, written.reason(), written.chargesErased()));
                });
            });
        });
    }

    /** Voids one charge on one record. Its case, if it has one, stays live. */
    public @NotNull CompletableFuture<Result> voidCharge(@NotNull Player by, @NotNull CriminalRecord record,
            @NotNull UUID chargeUuid, @NotNull String reason) {
        UUID voidedBy = by.getUniqueId();
        return guarded(() -> {
            CaseRecordEraser.Preview preview = eraser.previewCharge(record, chargeUuid);
            VoidRules.chargeRefusal(reason, preview, chargeUuid).ifPresent(RecordVoider::refuse);
            VoidedCharge charge = VoidRules.chargeIn(preview, chargeUuid).orElseThrow();
            VoidSnapshot snapshot = VoidSnapshot.of(UUID.randomUUID(), VoidKind.CHARGE, charge.caseId(),
                    clock.getAsLong(), voidedBy, reason.trim(), preview);
            return onMain(store.write(snapshot)).thenCompose(_ -> {
                RecordVoid written = snapshot.header();
                voids.put(written);
                return finish(written, attempt(() -> eraser.eraseCharge(record, chargeUuid)),
                        new ChargeVoidedEvent(charge.criminal(), charge.caseId(), charge.wantedPoints(), voidedBy,
                                written.reason()));
            });
        });
    }

    /** Runs the eraser again for a void whose records were not cleared. Announces nothing. */
    public @NotNull CompletableFuture<Result> clearRecords(@NotNull UUID voidUuid) {
        return guarded(() -> {
            RecordVoid current = refuseReview(voidUuid, VoidRules.ReviewAction.CLEAR_RECORDS);
            return onMain(store.charges(voidUuid)).thenCompose(charges -> {
                CompletableFuture<CaseRecordEraser.Outcome> erasing = current.kind() == VoidKind.CASE
                        ? eraser.erase(Objects.requireNonNull(current.caseId(), "caseId"), VoidRules.criminals(charges))
                        : eraseCharge(charges);
                return finish(current, erasing, null);
            });
        });
    }

    /**
     * Files the void's charges again and deletes the void. A case void also brings the case back,
     * {@link InvestigationStatus#COLD} if its status needed a scene.
     * <p>
     * Everything that can fail is loaded first - the charges with their records, and the case,
     * side by side - and the void is deleted before anything is filed. Only the reviewer whose
     * delete removed the row files the charges, so two reviewers reinstating at once cannot file
     * them twice.
     */
    public @NotNull CompletableFuture<Void> reinstate(@NotNull Player by, @NotNull UUID voidUuid) {
        String actor = by.getUniqueId().toString();
        return guarded(() -> {
            RecordVoid current = refuseReview(voidUuid, VoidRules.ReviewAction.REINSTATE);
            CompletableFuture<List<VoidedCharge>> charges = onMain(store.charges(voidUuid));
            CompletableFuture<Map<UUID, CriminalRecord>> recordsByPlayer = charges.thenCompose(this::recordsOf);
            CompletableFuture<Optional<MurderInvestigationDto>> dto = onMain(caseOf(current));
            return CompletableFuture.allOf(recordsByPlayer, dto)
                    .thenCompose(_ -> onMain(store.delete(voidUuid)))
                    .thenAccept(deleted -> {
                        voids.remove(voidUuid);
                        if (deleted == 0) {
                            refuse(VoidRefusal.NOT_VOIDED);
                        }
                        refile(actor, voidUuid, charges.join(), recordsByPlayer.join());
                        dto.join().ifPresent(this::bringBack);
                    });
        });
    }

    /**
     * Marks the void upheld, which takes it off the list to review. Completes with the void as it
     * stands now. Waits for the records to be cleared, like reinstating. Only the reviewer whose mark
     * changed the row is answered with the void; a second is refused.
     */
    public @NotNull CompletableFuture<RecordVoid> uphold(@NotNull Player by, @NotNull UUID voidUuid) {
        UUID reviewedBy = by.getUniqueId();
        return guarded(() -> {
            RecordVoid current = refuseReview(voidUuid, VoidRules.ReviewAction.UPHOLD);
            long reviewedAt = clock.getAsLong();
            return onMain(store.markUpheld(voidUuid, reviewedAt, reviewedBy)).thenApply(marked -> {
                if (marked == 0) {
                    refuse(voids.find(voidUuid).isEmpty() ? VoidRefusal.NOT_VOIDED : VoidRefusal.ALREADY_UPHELD);
                }
                RecordVoid upheld = voids.find(voidUuid).orElse(current).withUpheld(reviewedAt, reviewedBy);
                voids.replaceIfPresent(upheld);
                return upheld;
            });
        });
    }

    /** Deletes a voided case outright: its rows, and with them its voids. */
    public @NotNull CompletableFuture<Void> deleteVoidedCase(@NotNull UUID voidUuid) {
        return guarded(() -> {
            RecordVoid current = refuseReview(voidUuid, VoidRules.ReviewAction.DELETE_CASE);
            UUID caseId = Objects.requireNonNull(current.caseId(), "caseId");
            // The rows cascade over every void naming the case, charge voids included.
            return onMain(teardown.deleteRows(caseId)).thenRun(() -> voids.removeCase(caseId));
        });
    }

    private void refuseCase(@NotNull MurderInvestigation investigation, @NotNull String reason) {
        VoidRules.reasonRefusal(reason).or(() -> caseRefusal(investigation)).ifPresent(RecordVoider::refuse);
    }

    private @NotNull RecordVoid refuseReview(@NotNull UUID voidUuid, @NotNull VoidRules.ReviewAction action) {
        Optional<RecordVoid> current = voids.find(voidUuid);
        VoidRules.reviewRefusal(current, action).ifPresent(RecordVoider::refuse);
        return current.orElseThrow();
    }

    /**
     * Waits for the eraser, then marks the void's records erased and announces the void. The event
     * fires whether or not the erase worked: the void stands either way, and is announced once.
     *
     * @param event what to announce, or null for a clear of an existing void
     */
    private @NotNull CompletableFuture<Result> finish(@NotNull RecordVoid written,
            @NotNull CompletableFuture<CaseRecordEraser.Outcome> erasing, @Nullable Event event) {
        return erasing.handle(Attempt::new).thenCompose(erased -> {
            if (erased.failure() != null) {
                Throwable failure = Failures.unwrap(erased.failure());
                warn("The records of void " + written.voidUuid() + " were not cleared", failure);
                announce(event);
                return CompletableFuture.completedFuture(new Result(written, null, failure));
            }
            return onMain(store.markRecordsErased(written.voidUuid())).handle(Attempt::new).thenApply(marked -> {
                RecordVoid now = written;
                Throwable failure = null;
                if (marked.failure() == null) {
                    now = written.withRecordsErased();
                } else {
                    failure = Failures.unwrap(marked.failure());
                    warn("The records of void " + written.voidUuid() + " were cleared but not marked so", failure);
                }
                voids.replaceIfPresent(now);
                announce(event);
                return new Result(now, erased.value(), failure);
            });
        });
    }

    private void announce(@Nullable Event event) {
        if (event != null) {
            events.publish(event);
        }
    }

    /** Erases a charge void's one charge from its record. A void holding none erases nothing. */
    private @NotNull CompletableFuture<CaseRecordEraser.Outcome> eraseCharge(@NotNull List<VoidedCharge> charges) {
        if (charges.isEmpty()) {
            return CompletableFuture.completedFuture(new CaseRecordEraser.Outcome(0, 0, 0, List.of()));
        }
        VoidedCharge charge = charges.getFirst();
        return onMain(records.getOrCreateCriminalRecord(charge.criminal()))
                .thenApply(record -> eraser.eraseCharge(record, charge.changeUuid()));
    }

    /**
     * The record of every player the charges were on. Created when missing, so a charge always has
     * one. Completes on the main thread.
     */
    private @NotNull CompletableFuture<Map<UUID, CriminalRecord>> recordsOf(@NotNull List<VoidedCharge> charges) {
        List<CompletableFuture<CriminalRecord>> lookups = VoidRules.criminals(charges).stream()
                .map(records::getOrCreateCriminalRecord)
                .toList();
        return onMain(CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))).thenApply(_ -> {
            Map<UUID, CriminalRecord> found = new HashMap<>();
            lookups.forEach(lookup -> {
                CriminalRecord record = lookup.join();
                found.put(record.getOwnerUniqueIdentifier(), record);
            });
            return found;
        });
    }

    /** The voided case's rows, for a case void; empty for a charge void. */
    private @NotNull CompletableFuture<Optional<MurderInvestigationDto>> caseOf(@NotNull RecordVoid recordVoid) {
        if (recordVoid.kind() != VoidKind.CASE) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        UUID caseId = Objects.requireNonNull(recordVoid.caseId(), "caseId");
        return persistence.loadOneDtoAsync(caseId).thenApply(dto -> {
            if (dto.isEmpty()) {
                throw new VoidRefusedException(VoidRefusal.CASE_ROWS_GONE);
            }
            return dto;
        });
    }

    /** Files each charge again as a new one on today's date, saying which void it came back from. */
    private static void refile(@NotNull String actor, @NotNull UUID voidUuid, @NotNull List<VoidedCharge> charges,
            @NotNull Map<UUID, CriminalRecord> recordsByPlayer) {
        String metadata = "reinstated:" + voidUuid;
        for (VoidedCharge charge : charges) {
            recordsByPlayer.get(charge.criminal()).recordWantedLevelChange(actor, charge.reason(), charge.caseId(),
                    charge.wantedPoints(), metadata, charge.sentenceMinutes(), charge.fineCents());
        }
    }

    /**
     * Registers the case again. A status needing a scene comes back cold, and the change is saved
     * once the case is registered: before that, nothing is listening to save it.
     */
    private void bringBack(@NotNull MurderInvestigationDto dto) {
        Optional<MurderInvestigation> built = persistence.buildUnregistered(dto);
        if (built.isEmpty()) {
            warn("The reinstated case " + dto.uniqueIdentifier() + " could not be built; its charges are filed again",
                    new IllegalStateException("the case did not build"));
            return;
        }
        MurderInvestigation investigation = built.get();
        InvestigationStatus status = VoidRules.reinstatedStatus(investigation.getStatus());
        boolean changed = status != investigation.getStatus();
        if (changed) {
            investigation.setStatus(status);
        }
        persistence.registerReinstated(investigation, dto);
        if (changed) {
            investigations.saveInDatabase(investigation);
        }
    }

    /**
     * Runs {@code work} as the one action running, refusing when another is. The work starts and the
     * future completes on the main thread.
     */
    private <T> @NotNull CompletableFuture<T> guarded(@NotNull Supplier<CompletableFuture<T>> work) {
        return CompletableFuture.runAsync(() -> {
            if (busy) {
                refuse(VoidRefusal.IN_PROGRESS);
            }
            busy = true;
        }, mainThread).thenCompose(_ -> {
            CompletableFuture<T> running;
            try {
                running = work.get();
            } catch (RuntimeException refused) {
                running = CompletableFuture.failedFuture(refused);
            }
            return running.whenComplete((_, _) -> busy = false);
        });
    }

    private static void refuse(@NotNull VoidRefusal refusal) {
        throw new VoidRefusedException(refusal);
    }

    private static <T> @NotNull CompletableFuture<T> attempt(@NotNull Supplier<T> work) {
        try {
            return CompletableFuture.completedFuture(work.get());
        } catch (RuntimeException failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }

    /** The same result, completed on the main thread. */
    private <T> @NotNull CompletableFuture<T> onMain(@NotNull CompletableFuture<T> future) {
        CompletableFuture<T> result = new CompletableFuture<>();
        future.whenComplete((value, failure) -> {
            try {
                mainThread.execute(() -> {
                    if (failure != null) {
                        result.completeExceptionally(Failures.unwrap(failure));
                    } else {
                        result.complete(value);
                    }
                });
            } catch (RuntimeException notScheduled) {
                // The plugin is shutting down.
                result.completeExceptionally(notScheduled);
            }
        });
        return result;
    }

    private void warn(@NotNull String what, @NotNull Throwable failure) {
        StyledLog.warn(logger, Component.text(what + ": " + failure.getMessage(), NamedTextColor.RED));
    }

    private record Attempt<T>(@Nullable T value, @Nullable Throwable failure) {
    }
}
