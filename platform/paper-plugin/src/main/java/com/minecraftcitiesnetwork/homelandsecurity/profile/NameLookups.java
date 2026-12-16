package com.minecraftcitiesnetwork.homelandsecurity.profile;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.util.Delays;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Looks up many names at once, for a screen that shows a page of players or governments.
 * <p>
 * Pass the keys whose names are not known yet and merge the answer into what is; a page turn then
 * asks only for the names it has not seen. Show each key with {@code PlayerNames.displayName(id,
 * names)}, which falls back when a name is missing.
 * <p>
 * Each key has {@link #DEADLINE} to answer, waited on through {@link Delays}, so one slow lookup
 * cannot hold a loading screen and no wait outlives the plugin. A key whose lookup fails or runs out
 * of time is left out, and is not a {@link Found#missing miss}: a screen keeps only a real miss as
 * the unknown name, so the next look asks for the others again.
 */
public final class NameLookups {

    /** How long one key's lookup may take before the screen shows without its name. */
    static final @NotNull Duration DEADLINE = Duration.ofSeconds(5);

    private NameLookups() {
    }

    /**
     * Where the lookups are started: a thread of their own each time, never the caller's. A lookup
     * can read a player file from disk before it hands back a future, and a find on a big list asks
     * for thousands, so starting them on the main thread stalls the server for that tick.
     */
    private static final @NotNull Executor OFF_MAIN = task -> Thread.ofVirtual().name("homeland-name-lookups").start(task);

    /**
     * What a lookup of many keys came to.
     *
     * @param names   the name of each key that has one
     * @param missing the keys nothing knows a name for. A key whose lookup failed or ran out of time is
     *                in neither.
     */
    public record Found<K>(@NotNull Map<K, String> names, @NotNull Set<K> missing) {

        public Found {
            names = Map.copyOf(names);
            missing = Set.copyOf(missing);
        }

        /** The names, with {@code unknown} for each missing key: what a screen can keep for good. */
        public @NotNull Map<K, String> keptAs(@NotNull String unknown) {
            Map<K, String> kept = new HashMap<>(names);
            missing.forEach(key -> kept.put(key, unknown));
            return kept;
        }
    }

    /**
     * What {@code lookup} finds for each of {@code keys}, as {@link #lookUp}: the names and the misses,
     * so a screen can keep a miss and not ask for it again. The future never fails.
     */
    public static <K> @NotNull CompletableFuture<Found<K>> lookUp(
            @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Collection<K> keys,
            @NotNull Function<? super K, CompletableFuture<Optional<String>>> lookup) {
        return lookUp(keys, lookup, DEADLINE, homelandDatabase.get());
    }

    /**
     * The name of each of {@code keys}, from {@code lookup}, as {@link #lookUp}, without the misses.
     * The future never fails.
     */
    public static <K> @NotNull CompletableFuture<Map<K, String>> all(
            @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Collection<K> keys,
            @NotNull Function<? super K, CompletableFuture<Optional<String>>> lookup) {
        return all(keys, lookup, homelandDatabase.get());
    }

    /** {@link #all(Supplier, Collection, Function)}, waiting on {@code delays}. */
    static <K> @NotNull CompletableFuture<Map<K, String>> all(
            @NotNull Collection<K> keys,
            @NotNull Function<? super K, CompletableFuture<Optional<String>>> lookup,
            @NotNull Delays delays) {
        return lookUp(keys, lookup, DEADLINE, delays).thenApply(Found::names);
    }

    /**
     * What {@code lookup} finds for each of {@code keys}. A lookup answering empty is a miss; one that
     * throws, fails or has not answered within {@code deadline} is neither found nor missing, so the
     * future never fails. {@code lookup} is called off the calling thread, and the future may complete
     * on any thread; a screen hops back with {@code MenuNavigator.onMain} before it shows anything. No
     * keys is nothing found at once.
     */
    static <K> @NotNull CompletableFuture<Found<K>> lookUp(
            @NotNull Collection<K> keys,
            @NotNull Function<? super K, CompletableFuture<Optional<String>>> lookup,
            @NotNull Duration deadline,
            @NotNull Delays delays) {
        if (keys.isEmpty()) {
            return CompletableFuture.completedFuture(new Found<>(Map.of(), Set.of()));
        }
        List<K> distinct = new ArrayList<>(new LinkedHashSet<>(keys)); // copied here: the caller may change its own
        return CompletableFuture.supplyAsync(() -> start(distinct, lookup, deadline, delays), OFF_MAIN)
                .thenCompose(Function.identity());
    }

    /** Starts a lookup for each key and gathers what they find. */
    private static <K> @NotNull CompletableFuture<Found<K>> start(
            @NotNull List<K> keys,
            @NotNull Function<? super K, CompletableFuture<Optional<String>>> lookup,
            @NotNull Duration deadline,
            @NotNull Delays delays) {
        Map<K, String> names = new ConcurrentHashMap<>();
        Set<K> missing = ConcurrentHashMap.newKeySet();
        List<CompletableFuture<?>> lookups = new ArrayList<>();
        for (K key : keys) {
            CompletableFuture<Optional<String>> name;
            try {
                name = lookup.apply(key);
            } catch (RuntimeException failed) {
                continue; // a name that will not resolve falls back where it is shown
            }
            // Empty is a miss; a failure or a lookup that ran out of time is neither. The deadline ends
            // this wait and not the lookup, which a later ask joins.
            lookups.add(delays.within(name, deadline)
                    .handle((answer, failure) -> {
                        if (failure == null) {
                            answer.ifPresentOrElse(found -> names.put(key, found), () -> missing.add(key));
                        }
                        return failure == null;
                    }));
        }
        return CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))
                .thenApply(_ -> new Found<>(names, missing));
    }

    /**
     * What the account lookups find for each player in {@code players}, as {@link #lookUp}. Only
     * nobody by that id is a miss: a name service that could not be asked is not.
     */
    public static @NotNull CompletableFuture<Found<UUID>> lookUpPlayers(
            @NotNull Supplier<AccountLookups> accountLookups, @NotNull Supplier<HomelandDatabase> homelandDatabase, @NotNull Collection<UUID> players) {
        return lookUp(players, accountLookups.get()::nameOrFailure, DEADLINE, homelandDatabase.get());
    }

    /** The name of each player in {@code players}, from the profile service, as {@link #all}. */
    public static @NotNull CompletableFuture<Map<UUID, String>> players(
            @NotNull Supplier<HomelandDatabase> homelandDatabaseSupplier, @NotNull Supplier<ProfileService> profileServiceSupplier,
            @NotNull Collection<UUID> players) {
        return all(homelandDatabaseSupplier, players, profileServiceSupplier.get()::getName);
    }

    /**
     * The name behind each stored actor identifier that is a player's UUID, keyed by the identifier
     * as stored, as {@link #all}. An identifier that is not a UUID, such as the console or a system
     * name, is left out: it renders as it is.
     */
    public static @NotNull CompletableFuture<Map<String, String>> actors(
            @NotNull Supplier<ProfileService> profileService, @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Collection<String> identifiers) {
        return actors(profileService.get(), homelandDatabase.get(), identifiers);
    }

    /** {@link #actors(Supplier, Supplier, Collection)}, from {@code profiles}, waiting on {@code delays}. */
    static @NotNull CompletableFuture<Map<String, String>> actors(
            @NotNull ProfileService profiles, @NotNull Delays delays, @NotNull Collection<String> identifiers) {
        List<String> players = new ArrayList<>();
        for (String identifier : identifiers) {
            if (uuid(identifier).isPresent()) {
                players.add(identifier);
            }
        }
        return all(players, identifier -> profiles.getName(UUID.fromString(identifier)), delays);
    }

    /**
     * {@code text} read as a UUID, or empty when it is not one, such as a stored actor that is the
     * console or a system name.
     */
    public static @NotNull Optional<UUID> uuid(@NotNull String text) {
        try {
            return Optional.of(UUID.fromString(text));
        } catch (IllegalArgumentException notAUuid) {
            return Optional.empty();
        }
    }
}
