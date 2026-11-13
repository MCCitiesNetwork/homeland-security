package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.service.FineCollectionService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What the plugin uses when Treasury is not installed.
 * <p>
 * Collects nothing and says so. Fines are still levied and recorded as owed, so a server that adds
 * Treasury later collects what was fined before it did.
 */
public class UnavailableFineCollection implements FineCollectionService {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public @NotNull CompletableFuture<Long> amountToTake(@NotNull UUID payer, long upToCents) {
        return CompletableFuture.completedFuture(0L);
    }

    @Override
    public @NotNull CompletableFuture<Result> transfer(
            @NotNull UUID payer,
            @NotNull String government,
            long cents,
            @NotNull String ledgerMessage,
            @NotNull String attemptKey) {
        return CompletableFuture.completedFuture(Result.UNAVAILABLE);
    }

    /** No name: without Treasury nothing can name a government until the server restarts with it. */
    @Override
    public @NotNull CompletableFuture<@Nullable String> displayName(@NotNull String government) {
        return CompletableFuture.completedFuture(null);
    }
}
