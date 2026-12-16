package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * A minigame dies with its player's session. Without this, a search abandoned by disconnect kept
 * its timer ticking headless, and the eventual timeout failed the investigation - possibly long
 * after the case had been released and claimed by somebody else, who watched their fresh case go
 * cold for a search they never ran.
 * <p>
 * Canceled, not timed out: cancel restores the world and the inventory and leaves the case
 * status untouched, so the search can simply be played again.
 */
public final class MinigameQuitListener implements Listener {

    private final @NotNull Supplier<MinigameManager> minigameManager;

    public MinigameQuitListener(@NotNull Supplier<MinigameManager> minigameManager) {
        this.minigameManager = minigameManager;
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        Optional<Minigame> found = minigameManager.get().getMinigameByPlayer(event.getPlayer());
        if (found.isEmpty()) {
            return;
        }
        Minigame minigame = found.orElseThrow();
        if (minigame.state() == MinigameState.RUNNING || minigame.state() == MinigameState.PAUSED) {
            minigame.cancel();
        }
    }
}
