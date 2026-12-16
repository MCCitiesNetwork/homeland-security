package com.minecraftcitiesnetwork.homelandsecurity.fine;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Stores fine debts.
 */
public class FineDebtModule implements FineDebtStore {

    private final @NotNull HomelandDatabase database;

    public FineDebtModule(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /** Completes once the row is committed, which is what a collection waits for before it transfers. */
    @Override
    public @NotNull CompletableFuture<Void> save(@NotNull FineDebt debt) {
        FineDebtEntity row = toRow(debt);
        return database.update(FineDebtMapper.class, mapper -> mapper.upsert(row));
    }

    /** Every debt that still has something to collect, which is all the plugin holds in memory. */
    @Override
    public @NotNull CompletableFuture<List<FineDebt>> loadUnsettled() {
        return database.query(FineDebtMapper.class, FineDebtMapper::selectUnsettled)
                .thenApply(rows -> rows.stream().map(FineDebtModule::fromRow).toList());
    }

    /** Every debt a jailing levied, settled or not: what erasing a case it answered for may refund. */
    @Override
    public @NotNull CompletableFuture<List<FineDebt>> loadByJailing(@NotNull UUID jailChangeUuid) {
        return database.query(FineDebtMapper.class, mapper -> mapper.selectByJailing(jailChangeUuid))
                .thenApply(rows -> rows.stream().map(FineDebtModule::fromRow).toList());
    }

    @Contract("_ -> new")
    public static @NotNull FineDebtEntity toRow(@NotNull FineDebt debt) {
        return new FineDebtEntity(
                debt.debtUuid(),
                debt.debtor(),
                debt.government(),
                debt.jailChangeUuid().orElse(null),
                debt.reason().orElse(null),
                debt.amountCents(),
                debt.paidCents(),
                debt.refundedCents(),
                debt.leviedAtEpochMs(),
                debt.settled(),
                debt.settledAtEpochMs().isPresent() ? Long.valueOf(debt.settledAtEpochMs().getAsLong()) : null,
                debt.attemptNumber(),
                debt.pendingAttemptCents().isPresent() ? Long.valueOf(debt.pendingAttemptCents().getAsLong()) : null
        );
    }

    @Contract("_ -> new")
    public static @NotNull FineDebt fromRow(@NotNull FineDebtEntity row) {
        Long settledAt = row.settledAtEpochMs();
        Long pending = row.pendingAttemptCents();
        return new FineDebt(
                row.debtUuid(),
                row.debtorUniqueIdentifier(),
                row.government(),
                Optional.ofNullable(row.jailChangeUuid()),
                Optional.ofNullable(row.reason()),
                row.amountCents(),
                row.paidCents(),
                row.refundedCents(),
                row.leviedAtEpochMs(),
                // The settled column is only the index loadUnsettled filters on; the time decides.
                settledAt == null ? OptionalLong.empty() : OptionalLong.of(settledAt),
                row.attemptNumber(),
                pending == null ? OptionalLong.empty() : OptionalLong.of(pending)
        );
    }
}
