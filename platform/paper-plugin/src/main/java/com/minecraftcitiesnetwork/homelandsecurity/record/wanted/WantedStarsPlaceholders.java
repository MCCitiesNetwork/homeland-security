package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.bukkit.plugin.Plugin;
import java.util.Optional;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Publishes a player's wanted level to everything outside this plugin: scoreboards, tab lists,
 * nametags, holograms.
 *
 * <pre>
 *   %hs_wanted_stars%   the star string, as configured in wanted-stars-config.yml
 *   %hs_wanted_points%  the raw wanted level, uncapped
 *   %hs_wanted%         yes or no, in the words of display-config.yml
 *   %hs_wanted_points_last_<days>%  the points filed in the last that many days, served or still
 *                       owed, less any taken back ({@link RecentWantedPoints})
 * </pre>
 *
 * <h2>It never blocks</h2>
 * A placeholder is resolved on the server thread, several times a second, for every player on a
 * scoreboard. So the wanted level is read only out of {@link
 * com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager#getCachedCriminalRecord(UUID)
 * getCachedCriminalRecord} - a map lookup - and a player whose record is not loaded reads as zero
 * for that pass rather than waiting on a query.
 * <p>
 * Online players are already loaded: {@code WantedAlertListener} fetches a joining player's record.
 * The uncached case is an offline lookup - a leaderboard, a hologram naming somebody who left - so
 * a miss also fires one background load, which makes the next pass correct. That load happens
 * <em>once per player per boot</em>: a lookup for somebody with no record does not cache its own
 * absence, so an unguarded warm would query the database on every single resolve for every player
 * who has never been wanted.
 *
 * @see WantedStarsConfig
 */
public class WantedStarsPlaceholders extends PlaceholderExpansion {

    /** The prefix players type: {@code %hs_...%}, matching the /hs command. */
    private static final @NotNull String IDENTIFIER = "hs";

    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull Supplier<WantedStarsConfig> wantedStarsConfig;

    /** What starts {@code %hs_wanted_points_last_<days>%}, after the {@code hs_} prefix. */
    private static final @NotNull String RECENT_PREFIX = "wanted_points_last_";

    /** Players a background load has already been fired for, so it is fired at most once each. */
    private final @NotNull Set<UUID> warmed = ConcurrentHashMap.newKeySet();

    public WantedStarsPlaceholders(@NotNull Plugin plugin, @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<WantedStarsConfig> wantedStarsConfig) {
        this.plugin = plugin;
        this.playerRecordManager = playerRecordManager;
        this.wantedStarsConfig = wantedStarsConfig;
    }

    @Override
    public @NotNull String getIdentifier() {
        return IDENTIFIER;
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    /** Survives a PlaceholderAPI reload, which would otherwise drop the expansion until a restart. */
    @Override
    public boolean persist() {
        return true;
    }

    /**
     * @param player the player asked about, which PlaceholderAPI may pass as null
     * @param params the placeholder without the {@code hs_} prefix
     * @return the value, or null to leave the placeholder unresolved - which shows it raw, and is
     *         the honest answer to a name this expansion does not know
     */
    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return null;
        }

        Optional<WantedStarsConfig> loaded = config();
        if (loaded.isEmpty()) {
            // Still inside the boot window: no answer reads as "not ready", a zero would read as
            // "not wanted" and put a clean line on screen for somebody who is.
            return null;
        }
        WantedStarsConfig config = loaded.orElseThrow();

        String asked = params.toLowerCase(Locale.ROOT);
        if (asked.startsWith(RECENT_PREFIX)) {
            return RecentWantedPoints.days(asked.substring(RECENT_PREFIX.length()))
                    .stream()
                    .mapToObj(days -> String.valueOf(recentWantedPoints(player.getUniqueId(), days)))
                    .findFirst()
                    .orElse(null);
        }

        int wantedPoints = wantedPoints(player.getUniqueId());

        return switch (asked) {
            case "wanted_stars" -> config.render(wantedPoints);
            case "wanted_points" -> String.valueOf(wantedPoints);
            case "wanted" -> DisplayValues.yesNo(wantedPoints > 0);
            default -> null;
        };
    }

    /**
     * The cached wanted level, and zero when there is nothing cached to read.
     * <p>
     * A miss also queues the record for loading, once, so the next resolve answers properly.
     */
    private int wantedPoints(@NotNull UUID playerUniqueIdentifier) {
        var cached = playerRecordManager.get().getCachedCriminalRecord(playerUniqueIdentifier);
        if (cached.isPresent()) {
            return cached.get().wantedLevel();
        }

        if (warmed.add(playerUniqueIdentifier)) {
            playerRecordManager.get().findCriminalRecord(playerUniqueIdentifier);
        }
        return 0;
    }

    /**
     * The points filed in the last {@code days} days, read off the cached record, and zero when there
     * is nothing cached to read, as {@link #wantedPoints} is.
     */
    private int recentWantedPoints(@NotNull UUID playerUniqueIdentifier, int days) {
        long since = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days);
        var cached = playerRecordManager.get().getCachedCriminalRecord(playerUniqueIdentifier);
        if (cached.isPresent()) {
            return RecentWantedPoints.filedSince(cached.get().wantedLevelHistory(), since);
        }

        if (warmed.add(playerUniqueIdentifier)) {
            playerRecordManager.get().findCriminalRecord(playerUniqueIdentifier);
        }
        return 0;
    }

    /**
     * The configuration, empty while it is still being loaded. Read on every resolve rather than
     * held, so a {@code /hs reload} takes effect without re-registering the expansion.
     */
    private @NotNull Optional<WantedStarsConfig> config() {
        try {
            return Optional.of(wantedStarsConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
