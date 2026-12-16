package com.minecraftcitiesnetwork.homelandsecurity.api.permission;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Best-effort permission mutations on players, online or offline, backed by LuckPerms.
 * <p>
 * Every operation resolves quietly when LuckPerms is missing - warned once in console - and never
 * completes exceptionally: permission grouping decorates jailing, it must not break it. Blank
 * names are skipped; a group does not have to exist in LuckPerms for its membership node to be
 * written or removed.
 */
public interface PermissionService {

    /** Whether a LuckPerms backend is present and enabled right now. */
    boolean isAvailable();

    /** Adds the player to each named permission group; memberships already held are no-ops. */
    @NotNull CompletableFuture<Void> addToGroups(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> groupNames);

    /** Removes the player from each named permission group; absent memberships are no-ops. */
    @NotNull CompletableFuture<Void> removeFromGroups(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> groupNames);

    /** Grants each plain permission node to the player. */
    @NotNull CompletableFuture<Void> addPermissions(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> permissions);

    /** Revokes each plain permission node from the player; absent nodes are no-ops. */
    @NotNull CompletableFuture<Void> removePermissions(@NotNull UUID playerUniqueIdentifier, @NotNull Collection<String> permissions);
}
