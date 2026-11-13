package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebtStore;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FineDebtMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FineDebtRow;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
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
        FineDebtRow row = toRow(debt);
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
    public static @NotNull FineDebtRow toRow(@NotNull FineDebt debt) {
        return new FineDebtRow(
                debt.debtUuid(),
                debt.debtor(),
                debt.government(),
                debt.jailChangeUuid(),
                debt.reason(),
                debt.amountCents(),
                debt.paidCents(),
                debt.refundedCents(),
                debt.leviedAtEpochMs(),
                debt.settled(),
                debt.settledAtEpochMs(),
                debt.attemptNumber(),
                debt.pendingAttemptCents()
        );
    }

    @Contract("_ -> new")
    public static @NotNull FineDebt fromRow(@NotNull FineDebtRow row) {
        return new FineDebt(
                row.debtUuid(),
                row.debtorUniqueIdentifier(),
                row.government(),
                row.jailChangeUuid(),
                row.reason(),
                row.amountCents(),
                row.paidCents(),
                row.refundedCents(),
                row.leviedAtEpochMs(),
                // The settled column is only the index loadUnsettled filters on; the time decides.
                row.settledAtEpochMs(),
                row.attemptNumber(),
                row.pendingAttemptCents()
        );
    }
}
