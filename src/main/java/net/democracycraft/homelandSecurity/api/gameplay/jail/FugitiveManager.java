package net.democracycraft.homelandSecurity.api.gameplay.jail;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface FugitiveManager {

    @NotNull Collection<Player> scanFugitives();
    void addFugitive(@NotNull Player player);

    /**
     * Removes the player from the in-memory fugitive cache only — the persisted status is left
     * untouched, so a relog restores it. Clearing fugitive status for real happens exclusively
     * through recapture (being jailed again).
     */
    void removeFugitive(@NotNull Player player);

    /**
     * Scans the player and flags them fugitive if they are jailed and outside every jail region.
     * Scans only ever <em>add</em> the flag: walking back into the region does not clear it.
     *
     * @return true if the player is (now) a fugitive
     */
    boolean scanFugitive(@NotNull Player player);

    boolean isFugitive(@NotNull Player player);

    /**
     * Restores the player's persisted fugitive status into the in-memory cache, used when they
     * join so a relog cannot launder the flag.
     *
     * @param player the joining player
     * @return a future resolving to whether the player is a fugitive
     */
    @NotNull CompletableFuture<Boolean> restoreFugitive(@NotNull Player player);

    /**
     * Clears fugitive status for real — cache and persistence. Two legitimate paths: recapture
     * (being jailed again, or dying and respawning back into custody) and release — a freed player
     * has no sentence to be a fugitive from. The accumulated time-as-fugitive ledger is preserved.
     *
     * @param player the recaptured or released player
     * @return a future completing once the cleared status is persisted
     */
    @NotNull CompletableFuture<Void> clearFugitive(@NotNull Player player);

    /**
     * Same as {@link #clearFugitive(Player)} for players who may be offline — a release does not
     * require the freed player to be connected.
     *
     * @param playerUniqueIdentifier the recaptured or released player
     * @return a future completing once the cleared status is persisted
     */
    @NotNull CompletableFuture<Void> clearFugitive(@NotNull UUID playerUniqueIdentifier);

}
