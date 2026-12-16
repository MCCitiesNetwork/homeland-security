package com.minecraftcitiesnetwork.homelandsecurity.profile;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.Skins;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The {@link ProfileService}: Java names from a {@link NameSource}, Java skins from Paper's
 * profile API, Bedrock names and skins from Floodgate and the Geyser Global API.
 * <p>
 * The split is decided by the UUID format alone. A Floodgate-format UUID (high bits zero, the
 * XUID in the low bits) can never be a Java account, so it goes straight to the Bedrock path;
 * everything else is a Java account, which is where linked Bedrock accounts already resolve.
 * Bedrock names use Floodgate's own async helpers when the plugin is installed and fall back to the
 * Global API directly when it is not, so historical Bedrock data keeps resolving either way. Bedrock
 * skins have no Floodgate helper and always use the Global API, which serves the Mojang-signed value
 * and signature Geyser uploaded when the player joined.
 * <p>
 * When the Java names come from Paper as well, one completed profile answers both the name and the
 * skin, and whichever is asked for first remembers the other.
 * <p>
 * Every answer is kept in memory for the rest of the run, so a second lookup is an already-complete
 * future. A miss - nobody has that name or id - is remembered for {@link #MISS_RETRY_AFTER}. A lookup
 * that could not be made, because the name service is unreachable or answered with an error, is not
 * a miss and is not remembered, so the next ask tries again. Through {@link ProfileService} both read
 * as empty, never exceptionally; the plugin's own callers that must tell them apart use
 * {@link AccountLookups}, where the second fails. A caller asking about an account while a lookup for
 * it is running joins that lookup instead of starting another.
 */
public class ProfileServiceImp implements ProfileService, AccountLookups {

    private static final @NotNull String GLOBAL_API = "https://api.geysermc.org";
    private static final @NotNull Duration HTTP_TIMEOUT = Duration.ofSeconds(5);
    private static final @NotNull String FALLBACK_PREFIX = ".";

    /** What an Xbox gamertag may hold: letters, digits and spaces, up to 15, and a modern "#1234" suffix. */
    private static final @NotNull Pattern GAMERTAG = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} ]{0,14}(#\\d{1,6})?");

    /**
     * How long a lookup that found nothing is not repeated. Without it, every menu that names such
     * an account sends the request again, and waits out the five-second timeout each time while the
     * service is down. Short, so a name or skin that does exist, or changes, still shows within
     * minutes.
     */
    static final @NotNull Duration MISS_RETRY_AFTER = Duration.ofMinutes(5);

    private final @NotNull NameSource javaNames;
    /** Completes Java profiles for their skins, and for their names when {@link #namesFromProfiles}. */
    private final @NotNull PaperProfileNameSource javaProfiles;
    /** Whether {@link #javaNames} is {@link #javaProfiles}, so a completed profile answers the name. */
    private final boolean namesFromProfiles;
    private final @NotNull Function<UUID, Optional<String>> knownNames;
    private final @NotNull InstantSource clock;
    private final @NotNull HttpClient httpClient;
    private final boolean floodgateAvailable;

    private final @NotNull Map<UUID, String> nameByUniqueIdentifier = new ConcurrentHashMap<>();
    /** Keyed by the lower-cased name. */
    private final @NotNull Map<String, UUID> uniqueIdentifierByName = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, ProfileProperty> skinByUniqueIdentifier = new ConcurrentHashMap<>();

    // Until when a lookup that found nothing is not asked again.
    private final @NotNull Map<UUID, Instant> nameMissUntil = new ConcurrentHashMap<>();
    /** Keyed by the lower-cased name. */
    private final @NotNull Map<String, Instant> uniqueIdentifierMissUntil = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, Instant> skinMissUntil = new ConcurrentHashMap<>();

    // Lookups still running, so callers asking at the same time share one. Each entry is dropped as
    // its lookup ends; what it found is kept in the maps above.
    private final @NotNull Map<UUID, CompletableFuture<Optional<String>>> nameLookups = new ConcurrentHashMap<>();
    /** Keyed by the name as typed, since a Bedrock name is remembered in the spelling it was asked for. */
    private final @NotNull Map<String, CompletableFuture<Optional<UUID>>> uniqueIdentifierLookups = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, CompletableFuture<Optional<ProfileProperty>>> skinLookups = new ConcurrentHashMap<>();
    private final @NotNull Map<UUID, CompletableFuture<Optional<PlayerProfile>>> profileLookups = new ConcurrentHashMap<>();

    /**
     * @param javaNames          where a Java account's name is looked up when the server has
     *                           never seen the player
     * @param floodgateAvailable whether Floodgate's API may be called. Only then is any Floodgate
     *                           class loaded.
     */
    public ProfileServiceImp(@NotNull NameSource javaNames, boolean floodgateAvailable) {
        this(javaNames,
                javaNames instanceof PaperProfileNameSource paper ? paper : new PaperProfileNameSource(),
                PlayerNames::knownName,
                InstantSource.system(),
                floodgateAvailable);
    }

    /**
     * For tests, which have no server to ask.
     *
     * @param javaProfiles completes Java profiles for their skins; when it is also
     *                     {@code javaNames}, for their names too
     * @param knownNames   the name this server already knows a player by, empty when it knows none
     */
    ProfileServiceImp(@NotNull NameSource javaNames,
                      @NotNull PaperProfileNameSource javaProfiles,
                      @NotNull Function<UUID, Optional<String>> knownNames,
                      @NotNull InstantSource clock,
                      boolean floodgateAvailable) {
        this.javaNames = Objects.requireNonNull(javaNames, "javaNames");
        this.javaProfiles = Objects.requireNonNull(javaProfiles, "javaProfiles");
        this.namesFromProfiles = javaNames == javaProfiles;
        this.knownNames = Objects.requireNonNull(knownNames, "knownNames");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.floodgateAvailable = floodgateAvailable;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .build();
    }

    /**
     * Whether this UUID is a Floodgate-format id: high bits zero, XUID in the low bits - the
     * {@code createJavaPlayerId} layout. A pure format check, no Floodgate classes involved, so
     * historical Bedrock UUIDs are recognized even on a server without the plugin.
     */
    public static boolean isBedrockId(@NotNull UUID uniqueIdentifier) {
        return uniqueIdentifier.getMostSignificantBits() == 0
                && uniqueIdentifier.getLeastSignificantBits() != 0;
    }

    /**
     * Answered from the server first, through {@link PlayerNames#knownName}: almost every player
     * this plugin names was on this server, so the network is only asked about an account it has
     * never seen, and a slow or unreachable lookup service no longer turns a known player into
     * nobody. What the server answers is cached like a lookup, so each player is resolved once.
     */
    @Override
    public @NotNull CompletableFuture<Optional<String>> getName(@NotNull UUID uniqueIdentifier) {
        return nameOrFailure(uniqueIdentifier).exceptionally(_ -> Optional.empty());
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOrFailure(@NotNull UUID uniqueIdentifier) {
        String cached = nameByUniqueIdentifier.get(uniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(cached));
        }

        Optional<String> known = knownNames.apply(uniqueIdentifier);
        if (known.isPresent()) {
            known.ifPresent(name -> remember(uniqueIdentifier, name));
            return CompletableFuture.completedFuture(known);
        }

        if (recentlyMissed(nameMissUntil, uniqueIdentifier)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return joinOrStart(nameLookups, uniqueIdentifier, () -> lookUpName(uniqueIdentifier)
                .thenApply(name -> {
                    if (name.isEmpty()) {
                        rememberMiss(nameMissUntil, uniqueIdentifier);
                    }
                    return name;
                }));
    }

    private @NotNull CompletableFuture<Optional<String>> lookUpName(@NotNull UUID uniqueIdentifier) {
        if (!isBedrockId(uniqueIdentifier)) {
            if (namesFromProfiles) {
                // Completing the profile has already remembered its name.
                return completedProfile(uniqueIdentifier)
                        .thenApply(profile -> profile.map(PlayerProfile::getName));
            }
            return javaNames.nameOf(uniqueIdentifier)
                    .thenApply(found -> {
                        found.ifPresent(name -> remember(uniqueIdentifier, name));
                        return found;
                    });
        }

        long xuid = uniqueIdentifier.getLeastSignificantBits();
        return resolveGamertag(xuid)
                .thenApply(gamertag -> gamertag.map(tag -> {
                    // Prefix + gamertag is the name the player carries in game.
                    String name = bedrockPrefix() + tag;
                    remember(uniqueIdentifier, name);
                    return name;
                }));
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> getUUID(@NotNull String name) {
        return uuidOrFailure(name).exceptionally(_ -> Optional.empty());
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOrFailure(@NotNull String name) {
        if (name.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        String key = name.toLowerCase(Locale.ROOT);
        UUID cached = uniqueIdentifierByName.get(key);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(cached));
        }

        if (recentlyMissed(uniqueIdentifierMissUntil, key)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return joinOrStart(uniqueIdentifierLookups, name, () -> lookUpUniqueIdentifier(name)
                .thenApply(found -> {
                    if (found.isEmpty()) {
                        rememberMiss(uniqueIdentifierMissUntil, key);
                    }
                    return found;
                }));
    }

    private @NotNull CompletableFuture<Optional<UUID>> lookUpUniqueIdentifier(@NotNull String name) {
        String prefix = bedrockPrefix();
        if (name.startsWith(prefix) && name.length() > prefix.length()) {
            // A prefixed name is Bedrock by construction; no Java service knows it.
            return resolveBedrockUuid(name, name.substring(prefix.length()));
        }

        return javaNames.uuidOf(name)
                .thenCompose(javaUuid -> {
                    javaUuid.ifPresent(found -> uniqueIdentifierByName.put(name.toLowerCase(Locale.ROOT), found));
                    if (javaUuid.isPresent()) {
                        return CompletableFuture.completedFuture(javaUuid);
                    }
                    // Second chance: a gamertag typed without its prefix.
                    return resolveBedrockUuid(prefix + name, name);
                });
    }

    @Override
    public @NotNull CompletableFuture<Optional<ProfileProperty>> getSkin(@NotNull UUID uniqueIdentifier) {
        ProfileProperty cached = skinByUniqueIdentifier.get(uniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(Optional.of(cached));
        }

        if (recentlyMissed(skinMissUntil, uniqueIdentifier)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return joinOrStart(skinLookups, uniqueIdentifier, () -> lookUpSkin(uniqueIdentifier)
                .thenApply(skin -> {
                    if (skin.isEmpty()) {
                        rememberMiss(skinMissUntil, uniqueIdentifier);
                    }
                    return skin;
                }))
                .exceptionally(_ -> Optional.empty());
    }

    private @NotNull CompletableFuture<Optional<ProfileProperty>> lookUpSkin(@NotNull UUID uniqueIdentifier) {
        if (!isBedrockId(uniqueIdentifier)) {
            // A completed profile carries the signed textures, and completing it remembers them.
            return completedProfile(uniqueIdentifier)
                    .thenApply(profile -> profile.flatMap(Skins::of));
        }

        long xuid = uniqueIdentifier.getLeastSignificantBits();
        return getJson(GLOBAL_API + "/v2/skin/" + xuid)
                .thenApply(json -> {
                    // No skin stored is an empty object, not an error: the player never joined a
                    // Geyser server with their current skin.
                    Optional<ProfileProperty> skin = json
                            .filter(body -> body.has("value") && body.has("signature"))
                            .flatMap(body -> Skins.of(body.get("value").getAsString(), body.get("signature").getAsString()));
                    skin.ifPresent(found -> skinByUniqueIdentifier.put(uniqueIdentifier, found));
                    return skin;
                });
    }

    /**
     * A Java account's completed profile. Paper completes it on its own profile thread, from its
     * cache when it can and from Mojang when it cannot. Its skin is remembered, and its name too
     * when the Java names come from Paper, so asking for the other afterwards is answered from
     * memory.
     */
    private @NotNull CompletableFuture<Optional<PlayerProfile>> completedProfile(@NotNull UUID uniqueIdentifier) {
        return joinOrStart(profileLookups, uniqueIdentifier, () -> javaProfiles.profileOf(uniqueIdentifier)
                .thenApply(found -> {
                    found.ifPresent(profile -> {
                        Skins.of(profile).ifPresent(skin -> skinByUniqueIdentifier.put(uniqueIdentifier, skin));
                        String name = profile.getName();
                        if (namesFromProfiles && name != null) {
                            remember(uniqueIdentifier, name);
                        }
                    });
                    return found;
                }));
    }

    /**
     * Joins the lookup already running for this key, or starts one. The entry is dropped when the
     * lookup ends, after the lookup has recorded what it found, so a caller arriving in between finds
     * the answer in one place or the other. Each caller gets its own copy, so no caller can complete
     * or time out the future the others share.
     */
    private static <K, V> @NotNull CompletableFuture<V> joinOrStart(@NotNull Map<K, CompletableFuture<V>> running,
                                                                   @NotNull K key,
                                                                   @NotNull Supplier<CompletableFuture<V>> lookup) {
        CompletableFuture<V> started = new CompletableFuture<>();
        CompletableFuture<V> existing = running.putIfAbsent(key, started);
        if (existing != null) {
            return existing.copy();
        }

        CompletableFuture<V> result;
        try {
            result = lookup.get();
        } catch (RuntimeException failure) {
            running.remove(key, started);
            started.completeExceptionally(failure);
            throw failure;
        }
        result.whenComplete((value, failure) -> {
            running.remove(key, started);
            if (failure != null) {
                started.completeExceptionally(failure);
            } else {
                started.complete(value);
            }
        });
        return started.copy();
    }

    private <K> boolean recentlyMissed(@NotNull Map<K, Instant> missUntil, @NotNull K key) {
        Instant until = missUntil.get(key);
        if (until == null) {
            return false;
        }
        if (clock.instant().isBefore(until)) {
            return true;
        }
        missUntil.remove(key, until);
        return false;
    }

    private <K> void rememberMiss(@NotNull Map<K, Instant> missUntil, @NotNull K key) {
        missUntil.put(key, clock.instant().plus(MISS_RETRY_AFTER));
    }

    /**
     * The gamertag of a XUID: Floodgate's own async helper when the plugin is installed, the
     * Global API directly when it is not.
     */
    private @NotNull CompletableFuture<Optional<String>> resolveGamertag(long xuid) {
        if (floodgateAvailable) {
            return FloodgateBridge.gamertagFor(xuid);
        }
        return getJson(GLOBAL_API + "/v2/xbox/gamertag/" + xuid)
                .thenApply(json -> json.filter(body -> body.has("gamertag")).map(body -> body.get("gamertag").getAsString()));
    }

    /**
     * Resolves a gamertag to its Floodgate-format UUID and caches both directions under the
     * prefixed display name.
     */
    private @NotNull CompletableFuture<Optional<UUID>> resolveBedrockUuid(@NotNull String displayName, @NotNull String gamertag) {
        CompletableFuture<Optional<Long>> xuidFuture = floodgateAvailable
                ? FloodgateBridge.xuidFor(gamertag)
                : pathSegment(gamertag)
                        .map(segment -> getJson(GLOBAL_API + "/v2/xbox/xuid/" + segment)
                                .thenApply(json -> json.filter(body -> body.has("xuid")).map(body -> body.get("xuid").getAsLong())))
                        .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()));

        return xuidFuture.thenApply(xuid -> xuid.map(id -> {
            UUID bedrockId = new UUID(0L, id);
            remember(bedrockId, displayName);
            return bedrockId;
        }));
    }

    /**
     * A typed name as one segment of a URL path, or empty when it cannot be a gamertag and nothing should
     * be sent. A gamertag is letters, digits and spaces, so a name typed to break the path, or to be read
     * as {@code .} or {@code ..}, which a server may resolve to another endpoint, is refused. A space is
     * legal and {@link URI#create} refuses it, so it is encoded. Floodgate writes a gamertag's spaces as
     * underscores in the name players see, so an underscore is read as the space it stands for. That
     * holds on both ways in: a name typed with the Bedrock prefix, and one typed without it that no Java
     * account has, so {@code Steve_Jobs} unknown to Mojang is asked of Xbox as {@code Steve Jobs} and,
     * found, is remembered under the prefixed {@code Steve_Jobs}, as Floodgate itself names it.
     */
    static @NotNull Optional<String> pathSegment(@NotNull String typed) {
        String gamertag = typed.replace('_', ' ');
        if (!GAMERTAG.matcher(gamertag).matches()) {
            return Optional.empty();
        }
        return Optional.of(URLEncoder.encode(gamertag, StandardCharsets.UTF_8).replace("+", "%20"));
    }

    private void remember(@NotNull UUID uniqueIdentifier, @NotNull String name) {
        nameByUniqueIdentifier.put(uniqueIdentifier, name);
        uniqueIdentifierByName.put(name.toLowerCase(Locale.ROOT), uniqueIdentifier);
    }

    private @NotNull String bedrockPrefix() {
        return floodgateAvailable ? FloodgateBridge.prefix() : FALLBACK_PREFIX;
    }

    /**
     * One small JSON GET against the Global API. Empty when the API answers that it has nothing, or with
     * a body that is not a JSON object. Fails when the API cannot be reached, is busy or errs: a
     * transport error, a 429 or a 5xx, none of which says the account does not exist.
     */
    private @NotNull CompletableFuture<Optional<JsonObject>> getJson(@NotNull String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(HTTP_TIMEOUT)
                .header("User-Agent", "HomelandSecurity-ProfileService/1.0")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    int status = response.statusCode();
                    if (status == 429 || status >= 500) {
                        throw new IllegalStateException("The Geyser Global API answered " + status + " for " + url);
                    }
                    if (status != 200) {
                        return Optional.<JsonObject>empty();
                    }
                    try {
                        JsonElement parsed = JsonParser.parseString(response.body());
                        return parsed.isJsonObject() ? Optional.of(parsed.getAsJsonObject()) : Optional.<JsonObject>empty();
                    } catch (RuntimeException malformedBody) {
                        return Optional.<JsonObject>empty();
                    }
                });
    }

    /**
     * The only class that touches Floodgate types. Nested so it only loads when the availability
     * probe passed - referencing {@code FloodgateApi} from the outer class body would risk a
     * NoClassDefFoundError on servers without the plugin.
     */
    private static final class FloodgateBridge {

        private FloodgateBridge() {
        }

        static @NotNull String prefix() {
            return FloodgateApi.getInstance().getPlayerPrefix();
        }

        /** Empty for a XUID with no gamertag; fails when Floodgate could not ask. */
        static @NotNull CompletableFuture<Optional<String>> gamertagFor(long xuid) {
            return FloodgateApi.getInstance().getGamertagFor(xuid).thenApply(Optional::ofNullable);
        }

        /** Empty for a gamertag nobody has; fails when Floodgate could not ask. */
        static @NotNull CompletableFuture<Optional<Long>> xuidFor(@NotNull String gamertag) {
            return FloodgateApi.getInstance().getXuidFor(gamertag).thenApply(Optional::ofNullable);
        }
    }
}
