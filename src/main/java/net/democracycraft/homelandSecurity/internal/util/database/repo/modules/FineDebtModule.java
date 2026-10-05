package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebtStore;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FineDebtDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FineDebtDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FineDebtDaoRepository;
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

    private final @NotNull FineDebtDaoRepository repository;

    public FineDebtModule(@NotNull FineDebtDaoRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Override
    public @NotNull CompletableFuture<Void> save(@NotNull FineDebt debt) {
        return repository.saveAsync(toRow(debt)).thenRun(() -> {});
    }

    /** Every debt that still has something to collect, which is all the plugin holds in memory. */
    @Override
    public @NotNull CompletableFuture<List<FineDebt>> loadUnsettled() {
        return repository.findByColumnAsync("settled", false)
                .thenApply(rows -> rows.stream().map(FineDebtModule::fromRow).toList());
    }

    /** Every debt a jailing levied, settled or not: what erasing a case it answered for may refund. */
    @Override
    public @NotNull CompletableFuture<List<FineDebt>> loadByJailing(@NotNull UUID jailChangeUuid) {
        return repository.findByColumnAsync("jail_change_uuid", jailChangeUuid)
                .thenApply(rows -> rows.stream().map(FineDebtModule::fromRow).toList());
    }

    @Contract("_ -> new")
    public static @NotNull FineDebtDao toRow(@NotNull FineDebt debt) {
        return FineDebtDaoImpl.builder()
                .debtUuid(debt.debtUuid())
                .debtorUniqueIdentifier(debt.debtor())
                .government(debt.government())
                .jailChangeUuid(debt.jailChangeUuid())
                .reason(debt.reason())
                .amountCents(debt.amountCents())
                .paidCents(debt.paidCents())
                .refundedCents(debt.refundedCents())
                .leviedAtEpochMs(debt.leviedAtEpochMs())
                .settled(debt.settled())
                .settledAtEpochMs(debt.settledAtEpochMs())
                .attemptNumber(debt.attemptNumber())
                .pendingAttemptCents(debt.pendingAttemptCents())
                .build();
    }

    @Contract("_ -> new")
    public static @NotNull FineDebt fromRow(@NotNull FineDebtDao row) {
        return new FineDebt(
                row.getDebtUuid(),
                row.getDebtorUniqueIdentifier(),
                row.getGovernment(),
                row.getJailChangeUuid(),
                row.getReason(),
                row.getAmountCents(),
                row.getPaidCents(),
                row.getRefundedCents(),
                row.getLeviedAtEpochMs(),
                // The settled column is only the index loadUnsettled filters on; the time decides.
                row.getSettledAtEpochMs(),
                row.getAttemptNumber(),
                row.getPendingAttemptCents()
        );
    }
}
