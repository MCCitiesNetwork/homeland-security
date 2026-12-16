package com.minecraftcitiesnetwork.homelandsecurity.profile;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The profile service's name lookups, for the plugin's own callers, telling "nobody" from "could not
 * ask". The published {@code ProfileService} answers empty for both, which a screen cannot keep for good
 * and a command cannot report: an unreachable name service is not the same as nobody by that name.
 * <p>
 * Each answer is empty when no account matches, and fails when the lookup could not be made, such as
 * when the name service cannot be reached. A failure is not remembered, so the next ask tries again.
 * Futures may complete on any thread.
 */
public interface AccountLookups {

    /** The player's name, empty when nothing knows the id. Fails when the lookup could not be made. */
    @NotNull CompletableFuture<Optional<String>> nameOrFailure(@NotNull UUID uniqueIdentifier);

    /** The UUID of whoever has this name now, empty when nobody has. Fails when the lookup could not be made. */
    @NotNull CompletableFuture<Optional<UUID>> uuidOrFailure(@NotNull String name);
}
