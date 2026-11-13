package net.democracycraft.homelandSecurity.internal.service;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The profile service's name lookups, for the plugin's own callers, telling "nobody" from "could not
 * ask". The published {@code ProfileService} answers null for both, which a screen cannot keep for good
 * and a command cannot report: an unreachable name service is not the same as nobody by that name.
 * <p>
 * Each answer is null when no account matches, and fails when the lookup could not be made, such as
 * when the name service cannot be reached. A failure is not remembered, so the next ask tries again.
 * Futures may complete on any thread.
 */
public interface AccountLookups {

    /** The player's name, or null when nothing knows the id. Fails when the lookup could not be made. */
    @NotNull CompletableFuture<@Nullable String> nameOrFailure(@NotNull UUID uniqueIdentifier);

    /** The UUID of whoever has this name now, or null. Fails when the lookup could not be made. */
    @NotNull CompletableFuture<@Nullable UUID> uuidOrFailure(@NotNull String name);
}
