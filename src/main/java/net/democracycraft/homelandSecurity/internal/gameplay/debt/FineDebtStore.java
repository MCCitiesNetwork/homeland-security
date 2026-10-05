package net.democracycraft.homelandSecurity.internal.gameplay.debt;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Where fine debts are kept. {@code FineDebtModule} is the database one; a test keeps them in a list.
 */
public interface FineDebtStore {

    @NotNull CompletableFuture<Void> save(@NotNull FineDebt debt);

    /** Every debt with something still to collect. */
    @NotNull CompletableFuture<List<FineDebt>> loadUnsettled();

    /** Every debt one jailing levied, settled or not. */
    @NotNull CompletableFuture<List<FineDebt>> loadByJailing(@NotNull UUID jailChangeUuid);
}
