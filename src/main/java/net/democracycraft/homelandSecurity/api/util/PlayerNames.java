package net.democracycraft.homelandSecurity.api.util;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.StringJoiner;
import java.util.UUID;

/**
 * Turns a player UUID into something worth showing a player.
 * <p>
 * Every menu used to resolve names its own way and fall back to the raw identifier, so a detective
 * reading a case file could be told the suspect was
 * {@code 8f14e45f-ceea-467a-9575-1b2c3d4e5f60}. Nothing here ever returns an identifier: an
 * unresolvable account reads as the configured unknown-player text instead.
 * <p>
 * Resolution is deliberately synchronous and never touches the network: the live name when the
 * player is online, otherwise the server's own profile cache, which already holds anyone who has
 * joined. That covers every player this plugin records, because a suspect, victim or prisoner had
 * to be on the server to become one. Callers that must resolve an account the server has never
 * seen should do the Mojang lookup themselves and pass the result to
 * {@link #displayName(UUID, String)}.
 */
public final class PlayerNames {

    private static final String DEFAULT_UNKNOWN_NAME = "Unknown Player";
    private static final String DEFAULT_NONE_TEXT = "none";

    private static volatile String unknownName = DEFAULT_UNKNOWN_NAME;
    private static volatile String noneText = DEFAULT_NONE_TEXT;

    private PlayerNames() {
    }

    /**
     * Applies the display texts from config.yml. Blank or missing values keep the defaults, so an
     * older config file that predates these keys still behaves sensibly.
     */
    public static void configure(@Nullable String configuredUnknownName, @Nullable String configuredNoneText) {
        unknownName = isBlank(configuredUnknownName) ? DEFAULT_UNKNOWN_NAME : configuredUnknownName;
        noneText = isBlank(configuredNoneText) ? DEFAULT_NONE_TEXT : configuredNoneText;
    }

    /** The text shown in place of a name that could not be resolved. */
    public static @NotNull String unknownName() {
        return unknownName;
    }

    /**
     * The best name available for this player, never an identifier.
     */
    public static @NotNull String displayName(@Nullable UUID playerId) {
        String known = knownName(playerId);
        return known == null ? unknownName : known;
    }

    /**
     * The name this server knows the player by, or null when it has never seen them. Never touches
     * the network: the live name when they are online, then the server's in-memory profile cache,
     * and only then their saved player file, which is a read from disk.
     */
    public static @Nullable String knownName(@Nullable UUID playerId) {
        if (playerId == null) {
            return null;
        }

        Player online = Bukkit.getPlayer(playerId);
        if (online != null) {
            return online.getName();
        }

        PlayerProfile cached = Bukkit.createProfile(playerId);
        if (cached.completeFromCache() && !isBlank(cached.getName())) {
            return cached.getName();
        }

        String saved = Bukkit.getOfflinePlayer(playerId).getName();
        return isBlank(saved) ? null : saved;
    }

    /**
     * The same, but preferring a name a caller already resolved (e.g. through Mojang) and only
     * falling back to local resolution when that lookup came back empty.
     */
    public static @NotNull String displayName(@Nullable UUID playerId, @Nullable String alreadyResolved) {
        return isBlank(alreadyResolved) ? displayName(playerId) : alreadyResolved;
    }

    /**
     * A comma-separated list of names, de-duplicated and order-preserving. An empty collection
     * reads as the configured none-text rather than an empty gap in the menu.
     */
    public static @NotNull String displayNames(@Nullable Collection<UUID> playerIds) {
        if (playerIds == null || playerIds.isEmpty()) {
            return noneText;
        }

        StringJoiner joined = new StringJoiner(", ");
        for (UUID playerId : new LinkedHashSet<>(playerIds)) {
            joined.add(displayName(playerId));
        }
        return joined.toString();
    }

    /**
     * Resolves an actor identifier that is either a player UUID or a plain text actor such as a
     * console or system name. Text identifiers render as typed, since that is already a name; a
     * UUID never renders as itself.
     *
     * @param actorIdentifier  the stored identifier
     * @param alreadyResolved  a name a caller resolved for it, or null
     */
    public static @NotNull String displayActor(@Nullable String actorIdentifier, @Nullable String alreadyResolved) {
        if (isBlank(actorIdentifier)) {
            return unknownName;
        }
        if (!isBlank(alreadyResolved)) {
            return alreadyResolved;
        }
        try {
            return displayName(UUID.fromString(actorIdentifier));
        } catch (IllegalArgumentException notAUuid) {
            return actorIdentifier;
        }
    }

    private static boolean isBlank(@Nullable String value) {
        return value == null || value.isBlank();
    }
}
