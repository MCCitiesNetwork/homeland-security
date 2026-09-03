package net.democracycraft.homelandSecurity.internal.service;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.democracycraft.democracyLib.api.cache.MojangServiceDemocracyCache;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.service.ProfileService;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * The {@link ProfileService}: Mojang lookups delegated untouched, Bedrock lookups answered from
 * Floodgate and the Geyser Global API.
 * <p>
 * The split is decided by the UUID format alone. A Floodgate-format UUID (high bits zero, the
 * XUID in the low bits) can never be a Mojang account, so it goes straight to the Bedrock path;
 * everything else goes straight to Mojang, where linked Bedrock accounts already resolve. Names
 * use Floodgate's own async helpers when the plugin is installed and fall back to the Global API
 * directly when it is not, so historical Bedrock data keeps resolving either way. Skins have no
 * Floodgate helper and always use the Global API, which serves the Mojang-signed value and
 * signature Geyser uploaded when the player joined.
 * <p>
 * Bedrock results are written into the delegate's cache maps, so the completed-future fast path
 * and every caller reading the shared cache treat both account kinds identically. Misses and
 * errors resolve to null, never exceptionally - the same contract the Mojang implementation
 * keeps.
 */
public class ProfileServiceImp implements ProfileService {

    private static final String GLOBAL_API = "https://api.geysermc.org";
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(5);
    private static final String FALLBACK_PREFIX = ".";

    private final @NotNull MojangService<HomelandSecurity> delegate;
    private final @NotNull HomelandSecurity plugin;
    private final @NotNull HttpClient httpClient;
    private final boolean floodgateAvailable;

    public ProfileServiceImp(
            @NotNull MojangService<HomelandSecurity> delegate,
            @NotNull HomelandSecurity plugin,
            boolean floodgateAvailable
    ) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.floodgateAvailable = floodgateAvailable;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .executor(delegate.getExecutorService())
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

    @Override
    public CompletableFuture<@Nullable String> getName(UUID uniqueIdentifier) {
        if (!isBedrockId(uniqueIdentifier)) {
            return delegate.getName(uniqueIdentifier);
        }

        String cached = getCache().getUniqueIdentifierToNameMap().get(uniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        long xuid = uniqueIdentifier.getLeastSignificantBits();
        return resolveGamertag(xuid)
                .thenApply(gamertag -> {
                    if (gamertag == null) {
                        return null;
                    }
                    // Prefix + gamertag is the name the player carries in game.
                    String name = bedrockPrefix() + gamertag;
                    getCache().getUniqueIdentifierToNameMap().put(uniqueIdentifier, name);
                    getCache().getNameToUniqueIdentifierMap().put(name.toLowerCase(Locale.ROOT), uniqueIdentifier);
                    return name;
                });
    }

    @Override
    public CompletableFuture<@Nullable UUID> getUUID(String name) {
        String prefix = bedrockPrefix();
        if (name.startsWith(prefix) && name.length() > prefix.length()) {
            // A prefixed name is Bedrock by construction; Mojang has nothing to say about it.
            return resolveBedrockUuid(name, name.substring(prefix.length()));
        }

        return delegate.getUUID(name).thenCompose(mojangUuid -> {
            if (mojangUuid != null) {
                return CompletableFuture.completedFuture(mojangUuid);
            }
            // Second chance: a gamertag typed without its prefix.
            return resolveBedrockUuid(prefix + name, name);
        });
    }

    @Override
    public CompletableFuture<@Nullable SkinDto> getSkin(UUID uniqueIdentifier) {
        if (!isBedrockId(uniqueIdentifier)) {
            return delegate.getSkin(uniqueIdentifier);
        }

        SkinDto cached = getCache().getUniqueIdentifierToSkinMap().get(uniqueIdentifier);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        long xuid = uniqueIdentifier.getLeastSignificantBits();
        return getJson(GLOBAL_API + "/v2/skin/" + xuid)
                .thenApply(json -> {
                    // No skin stored is an empty object, not an error: the player never joined a
                    // Geyser server with their current skin.
                    if (json == null || !json.has("value") || !json.has("signature")) {
                        return null;
                    }
                    SkinDto skin = SkinDto.of(json.get("value").getAsString(), json.get("signature").getAsString());
                    getCache().getUniqueIdentifierToSkinMap().put(uniqueIdentifier, skin);
                    return skin;
                });
    }

    /**
     * The gamertag of a XUID: Floodgate's own async helper when the plugin is installed, the
     * Global API directly when it is not.
     */
    private @NotNull CompletableFuture<@Nullable String> resolveGamertag(long xuid) {
        if (floodgateAvailable) {
            return FloodgateBridge.gamertagFor(xuid);
        }
        return getJson(GLOBAL_API + "/v2/xbox/gamertag/" + xuid)
                .thenApply(json -> json != null && json.has("gamertag") ? json.get("gamertag").getAsString() : null);
    }

    /**
     * Resolves a gamertag to its Floodgate-format UUID and caches both directions under the
     * prefixed display name.
     */
    private @NotNull CompletableFuture<@Nullable UUID> resolveBedrockUuid(@NotNull String displayName, @NotNull String gamertag) {
        CompletableFuture<@Nullable Long> xuidFuture = floodgateAvailable
                ? FloodgateBridge.xuidFor(gamertag)
                : getJson(GLOBAL_API + "/v2/xbox/xuid/" + gamertag)
                        .thenApply(json -> json != null && json.has("xuid") ? json.get("xuid").getAsLong() : null);

        return xuidFuture.thenApply(xuid -> {
            if (xuid == null) {
                return null;
            }
            UUID bedrockId = new UUID(0L, xuid);
            getCache().getNameToUniqueIdentifierMap().put(displayName.toLowerCase(Locale.ROOT), bedrockId);
            getCache().getUniqueIdentifierToNameMap().put(bedrockId, displayName);
            return bedrockId;
        });
    }

    private @NotNull String bedrockPrefix() {
        return floodgateAvailable ? FloodgateBridge.prefix() : FALLBACK_PREFIX;
    }

    /**
     * One small JSON GET against the Global API, resolving to null on any non-200, parse failure
     * or transport error - the delegate's swallow-to-null contract.
     */
    private @NotNull CompletableFuture<@Nullable JsonObject> getJson(@NotNull String url) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(HTTP_TIMEOUT)
                .header("User-Agent", "HomelandSecurity-ProfileService/1.0")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() != 200) {
                        return null;
                    }
                    try {
                        JsonElement parsed = JsonParser.parseString(response.body());
                        return parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
                    } catch (RuntimeException malformedBody) {
                        return null;
                    }
                })
                .exceptionally(transportFailure -> null);
    }

    @Override
    public @NotNull ExecutorService getExecutorService() {
        return delegate.getExecutorService();
    }

    @Override
    public @NotNull String getServiceName() {
        return "ProfileService";
    }

    @Override
    public @NotNull HomelandSecurity getBoundPlugin() {
        return plugin;
    }

    @Override
    public MojangServiceDemocracyCache getCache() {
        // The delegate's cache, shared on purpose: Bedrock results live in the same maps every
        // existing caller already reads.
        return delegate.getCache();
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

        static @NotNull CompletableFuture<@Nullable String> gamertagFor(long xuid) {
            return FloodgateApi.getInstance().getGamertagFor(xuid)
                    .exceptionally(_ -> null);
        }

        static @NotNull CompletableFuture<@Nullable Long> xuidFor(@NotNull String gamertag) {
            return FloodgateApi.getInstance().getXuidFor(gamertag)
                    .exceptionally(_ -> null);
        }
    }
}
