package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Resolves a player argument (name or UUID) into a target for commands that show or mutate player
 * data. Resolution order: exact online match, UUID literal, the server's offline-player cache, and
 * finally a Mojang account lookup — so a valid account resolves even if the player is offline or
 * has never joined this server. Only a name no Mojang account owns resolves to null.
 * <p>
 * The returned future may complete on a Mojang service thread; callers that touch Bukkit state
 * with the result must hop back to the main thread.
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

    private PlayerTargetResolver() {
    }

    /**
     * Resolves the given name or UUID string, or null when no account matches.
     */
    public static @NotNull CompletableFuture<@Nullable ResolvedTarget> resolve(
            @NotNull HomelandSecurity plugin,
            @NotNull String input
    ) {
        // Exact online match by name.
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            return CompletableFuture.completedFuture(new ResolvedTarget(online.getUniqueId(), online.getName(), true));
        }

        // UUID literal: accepted as-is, with the display name resolved through Mojang.
        try {
            UUID uuid = UUID.fromString(input);
            Player onlineById = Bukkit.getPlayer(uuid);
            if (onlineById != null) {
                return CompletableFuture.completedFuture(new ResolvedTarget(uuid, onlineById.getName(), true));
            }
            return plugin.getMojangService().getName(uuid)
                    .thenApply(name -> new ResolvedTarget(uuid, name != null ? name : input, false))
                    .exceptionally(ex -> new ResolvedTarget(uuid, input, false));
        } catch (IllegalArgumentException notAUuid) {
            // fall through to name-based resolution
        }

        // The server's own offline-player cache: no network round-trip for known players.
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(input);
        if (cached != null) {
            return CompletableFuture.completedFuture(new ResolvedTarget(
                    cached.getUniqueId(),
                    cached.getName() != null ? cached.getName() : input,
                    false));
        }

        // Mojang account lookup: a valid name resolves even if never seen on this server.
        return plugin.getMojangService().getUUID(input)
                .thenApply(uuid -> uuid == null ? null : new ResolvedTarget(uuid, input, false))
                .exceptionally(ex -> null);
    }
}
