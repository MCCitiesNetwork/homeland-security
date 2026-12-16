package com.minecraftcitiesnetwork.homelandsecurity.profile;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.util.Delays;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves a player argument (name or UUID) into a target for commands that show or mutate player
 * data. Resolution order: exact online match, UUID literal, the server's offline-player cache, and
 * finally a Mojang account lookup — so a valid account resolves even if the player is offline or
 * has never joined this server. Only a name no account owns resolves to empty.
 * <p>
 * A lookup that could not be made, such as one whose name service is unreachable, fails the future
 * instead, and so does one that has not answered within {@link #LOOKUP_TIMEOUT}, waited on through
 * {@link Delays}. An unreachable name service is not the same as nobody by that name. It asks
 * through {@link AccountLookups}, which tells the two apart, where the published
 * {@code ProfileService} answers null for both.
 * <p>
 * The returned future may complete on a Mojang service thread. A screen hands it to
 * {@code MenuNavigator.show}, which shows the loading screen while it waits, builds on the main
 * thread and logs a failure once. A command hops back with {@code CommandPlayers.withTarget}, which
 * says the lookup failed.
 */
public final class PlayerTargetResolver {

    /**
     * A resolved command target.
     *
     * @param uniqueIdentifier the player's UUID
     * @param name             the best display name available: the live name when online, the
     *                         Mojang-resolved name for UUID input, otherwise the input as typed
     * @param online           whether the player is currently online
     */
    public record ResolvedTarget(@NotNull UUID uniqueIdentifier, @NotNull String name, boolean online) {}

    /** How long an account lookup may take before it is reported as failed rather than waited on. */
    static final @NotNull Duration LOOKUP_TIMEOUT = Duration.ofSeconds(15);

    private PlayerTargetResolver() {
    }

    /**
     * The player this server knows by exactly {@code name}: one online, or one in its offline-player
     * cache. Asks no name service, so it never waits. Empty when the server knows nobody by that name.
     */
    public static @NotNull Optional<UUID> knownId(@NotNull String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(online.getUniqueId());
        }
        return Optional.ofNullable(Bukkit.getOfflinePlayerIfCached(name)).map(OfflinePlayer::getUniqueId);
    }

    /**
     * Whether {@link #knownId} finds {@code name}. A find box that also takes a case reference reads
     * such a name as the player, since a name such as "Cafe" is also the start of a reference.
     */
    public static boolean knowsName(@NotNull String name) {
        return knownId(name).isPresent();
    }

    /**
     * Resolves the given name or UUID string, or empty when no account matches. Fails when the
     * account lookup fails or does not answer in time.
     */
    public static @NotNull CompletableFuture<Optional<ResolvedTarget>> resolve(
            @NotNull Supplier<AccountLookups> accountLookups, @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull String input
    ) {
        return resolve(accountLookups.get(), input, LOOKUP_TIMEOUT, homelandDatabase.get());
    }

    /**
     * {@link #resolve(Supplier, Supplier, String)}, against {@code accounts}, with its own time limit
     * waited on through {@code delays}.
     */
    static @NotNull CompletableFuture<Optional<ResolvedTarget>> resolve(
            @NotNull AccountLookups accounts,
            @NotNull String input,
            @NotNull Duration timeout,
            @NotNull Delays delays
    ) {
        // Exact online match by name.
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            return CompletableFuture.completedFuture(Optional.of(new ResolvedTarget(online.getUniqueId(), online.getName(), true)));
        }

        // UUID literal: accepted as-is, with the display name resolved through Mojang. The id is the
        // answer, so a name lookup that fails only leaves the input standing in for the name.
        Optional<UUID> literal = NameLookups.uuid(input);
        if (literal.isPresent()) {
            UUID uuid = literal.get();
            Player onlineById = Bukkit.getPlayer(uuid);
            if (onlineById != null) {
                return CompletableFuture.completedFuture(Optional.of(new ResolvedTarget(uuid, onlineById.getName(), true)));
            }
            return delays.within(accounts.nameOrFailure(uuid), timeout)
                    .thenApply(name -> Optional.of(new ResolvedTarget(uuid, name.orElse(input), false)))
                    .exceptionally(_ -> Optional.of(new ResolvedTarget(uuid, input, false)));
        }

        // The server's own offline-player cache: no network round-trip for known players.
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(input);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(new ResolvedTarget(
                    cached.getUniqueId(),
                    cached.getName() != null ? cached.getName() : input,
                    false)));
        }

        // Account lookup: a valid name resolves even if never seen on this server. Empty is nobody by
        // that name; a failure or a lookup still running at the time limit fails the future.
        return delays.within(accounts.uuidOrFailure(input), timeout)
                .thenApply(found -> found.map(id -> new ResolvedTarget(id, input, false)));
    }
}
