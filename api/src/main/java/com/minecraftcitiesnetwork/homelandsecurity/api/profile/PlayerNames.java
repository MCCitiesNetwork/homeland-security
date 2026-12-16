package com.minecraftcitiesnetwork.homelandsecurity.api.profile;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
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

    private static final @NotNull String DEFAULT_UNKNOWN_NAME = "Unknown Player";

    private static final @NotNull String DEFAULT_NONE_TEXT = "none";

    /**
     * What a staff member's name follows in a stored actor of the older form, {@code player:Steve}.
     * {@link #displayActor(String)} still reads it; the plugin now writes the account's UUID instead,
     * which a rename cannot make stale.
     */
    public static final @NotNull String PLAYER_ACTOR_PREFIX = "player:";

    /** What the console and any other staff actor of that kind start with: {@code admin:console}. */
    public static final @NotNull String ADMIN_ACTOR_PREFIX = "admin:";

    /**
     * What every actor of the plugin's own starts with: {@code system:case-solved}. The plugin's own
     * actors are written by composing this, so the writers and {@link #displayActor(String)} share it.
     */
    public static final @NotNull String SYSTEM_ACTOR_PREFIX = "system:";

    private static final @NotNull String DEFAULT_CONSOLE_NAME = "Console";

    private static final @NotNull String DEFAULT_SYSTEM_NAME = "Automatic";

    /** The console as a stored actor. */
    public static final @NotNull String CONSOLE_ACTOR = ADMIN_ACTOR_PREFIX + "console";

    private static volatile @NotNull String unknownName = DEFAULT_UNKNOWN_NAME;
    private static volatile @NotNull String consoleName = DEFAULT_CONSOLE_NAME;
    private static volatile @NotNull String systemName = DEFAULT_SYSTEM_NAME;
    private static volatile @NotNull String noneText = DEFAULT_NONE_TEXT;

    private PlayerNames() {
    }

    /**
     * Applies the display texts from config.yml. Blank values keep the defaults, so an
     * older config file that predates these keys still behaves sensibly.
     */
    public static void configure(@NotNull String configuredUnknownName, @NotNull String configuredNoneText) {
        // Checked first: the two fields are replaced one by one, and a null halfway leaves a mix.
        Objects.requireNonNull(configuredUnknownName, "configuredUnknownName");
        Objects.requireNonNull(configuredNoneText, "configuredNoneText");
        unknownName = isBlank(configuredUnknownName) ? DEFAULT_UNKNOWN_NAME : configuredUnknownName;
        noneText = isBlank(configuredNoneText) ? DEFAULT_NONE_TEXT : configuredNoneText;
    }

    /**
     * Applies what the console and the plugin itself are called where a screen says who did
     * something. Blank values keep the defaults.
     */
    public static void configureActors(@NotNull String configuredConsoleName, @NotNull String configuredSystemName) {
        // Checked first, as configure does: the two fields are replaced one by one.
        Objects.requireNonNull(configuredConsoleName, "configuredConsoleName");
        Objects.requireNonNull(configuredSystemName, "configuredSystemName");
        consoleName = isBlank(configuredConsoleName) ? DEFAULT_CONSOLE_NAME : configuredConsoleName;
        systemName = isBlank(configuredSystemName) ? DEFAULT_SYSTEM_NAME : configuredSystemName;
    }

    /** The text shown in place of a name that could not be resolved. */
    public static @NotNull String unknownName() {
        return unknownName;
    }

    /**
     * The best name available for this player, never an identifier.
     */
    public static @NotNull String displayName(@NotNull UUID playerId) {
        return knownName(playerId).orElse(unknownName);
    }

    /**
     * The name this server knows the player by, or empty when it has never seen them. Never touches
     * the network: the live name when they are online, then the server's in-memory profile cache,
     * and only then their saved player file, which is a read from disk.
     */
    public static @NotNull Optional<String> knownName(@NotNull UUID playerId) {
        Player online = Bukkit.getPlayer(playerId);
        if (online != null) {
            return Optional.of(online.getName());
        }

        PlayerProfile cached = Bukkit.createProfile(playerId);
        // The name is there only once the profile has been completed, so it is read after.
        if (cached.completeFromCache()) {
            String cachedName = cached.getName();
            if (cachedName != null && !isBlank(cachedName)) {
                return Optional.of(cachedName);
            }
        }

        String saved = Bukkit.getOfflinePlayer(playerId).getName();
        return saved == null || isBlank(saved) ? Optional.empty() : Optional.of(saved);
    }

    /**
     * The same, but preferring a name a caller already resolved (e.g. through Mojang) and only
     * falling back to local resolution when that lookup came back blank.
     */
    public static @NotNull String displayName(@NotNull UUID playerId, @NotNull String alreadyResolved) {
        return isBlank(alreadyResolved) ? displayName(playerId) : alreadyResolved;
    }

    /**
     * The same, preferring the name {@code resolved} holds for the player, if it holds one.
     */
    public static @NotNull String displayName(@NotNull UUID playerId, @NotNull Map<UUID, String> resolved) {
        String name = resolved.get(playerId);
        return name == null ? displayName(playerId) : displayName(playerId, name);
    }

    /**
     * A comma-separated list of names, de-duplicated and order-preserving. An empty collection
     * reads as the configured none-text rather than an empty gap in the menu.
     */
    public static @NotNull String displayNames(@NotNull Collection<UUID> playerIds) {
        if (playerIds.isEmpty()) {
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
     * console or system name. A staff member stored as {@code player:<name>} renders as the name,
     * the console and the plugin's own actors as config.yml calls them, any other text as stored,
     * and a UUID never as itself. A blank identifier reads as the unknown name.
     *
     * @param actorIdentifier  the stored identifier
     * @param alreadyResolved  a name a caller resolved for it; blank when it has none
     */
    public static @NotNull String displayActor(@NotNull String actorIdentifier, @NotNull String alreadyResolved) {
        if (isBlank(actorIdentifier)) {
            return unknownName;
        }
        if (!isBlank(alreadyResolved)) {
            return alreadyResolved;
        }
        try {
            return displayName(UUID.fromString(actorIdentifier));
        } catch (IllegalArgumentException notAUuid) {
            return storedActor(actorIdentifier);
        }
    }

    /**
     * What is stored is the audit trail's wording, not the reader's: {@code player:<name>} for a
     * staff member, {@code admin:console}, and {@code system:<what>} for what the plugin did by itself.
     * The kind is decided first. A kind that carries a name, {@code player:} and {@code admin:}, with
     * nothing usable after it reads as the unknown name, never as the stored form. {@code system:} is
     * the system's name whatever follows it; text of no known kind is shown as stored.
     */
    private static @NotNull String storedActor(@NotNull String actorIdentifier) {
        if (actorIdentifier.startsWith(PLAYER_ACTOR_PREFIX)) {
            return nameAfter(actorIdentifier, PLAYER_ACTOR_PREFIX);
        }
        if (actorIdentifier.equals(CONSOLE_ACTOR)) {
            return consoleName;
        }
        if (actorIdentifier.startsWith(ADMIN_ACTOR_PREFIX)) {
            return nameAfter(actorIdentifier, ADMIN_ACTOR_PREFIX);
        }
        return actorIdentifier.startsWith(SYSTEM_ACTOR_PREFIX) ? systemName : actorIdentifier;
    }

    private static @NotNull String nameAfter(@NotNull String actorIdentifier, @NotNull String prefix) {
        String name = actorIdentifier.substring(prefix.length()).strip();
        return name.isEmpty() ? unknownName : name;
    }

    /** The same with no resolved name, which {@link #displayActor(String, String)} reads when it is blank. */
    public static @NotNull String displayActor(@NotNull String actorIdentifier) {
        return displayActor(actorIdentifier, "");
    }

    /** The same, preferring the name {@code resolved} holds for this identifier, if it holds one. */
    public static @NotNull String displayActor(@NotNull String actorIdentifier, @NotNull Map<String, String> resolved) {
        String name = resolved.get(actorIdentifier);
        return name == null ? displayActor(actorIdentifier) : displayActor(actorIdentifier, name);
    }

    private static boolean isBlank(@NotNull String value) {
        return value.isBlank();
    }
}
