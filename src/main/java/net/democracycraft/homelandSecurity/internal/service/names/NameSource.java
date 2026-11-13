package net.democracycraft.homelandSecurity.internal.service.names;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Where a Java account's name is looked up when this server has never seen the player. Namebook
 * when it is installed, Paper's own profile lookup when it is not.
 * <p>
 * Both methods may complete on any thread. Empty is nobody by that name or id. A lookup that could
 * not be made, such as one whose service is unreachable, may complete exceptionally instead, which
 * the profile service does not remember as a miss; a source that cannot tell the two apart answers
 * empty.
 */
public interface NameSource {

    /** The player's current name, or empty when nobody knows the UUID. */
    @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player);

    /** The UUID of whoever has this name now, or empty. */
    @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name);
}
