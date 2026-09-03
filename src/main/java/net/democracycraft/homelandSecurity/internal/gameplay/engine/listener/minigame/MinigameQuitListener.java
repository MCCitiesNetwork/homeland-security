package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.MinigameState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A minigame dies with its player's session. Without this, a search abandoned by disconnect kept
 * its timer ticking headless, and the eventual timeout failed the investigation - possibly long
 * after the case had been released and claimed by somebody else, who watched their fresh case go
 * cold for a search they never ran.
 * <p>
 * Canceled, not timed out: cancel restores the world and the inventory and leaves the case
 * status untouched, so the search can simply be played again.
 */
public class MinigameQuitListener implements Listener {

    private final @NotNull HomelandSecurity plugin;

    public MinigameQuitListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        Minigame minigame = plugin.getMinigameManager().getMinigameByPlayer(event.getPlayer());
        if (minigame == null) {
            return;
        }
        if (minigame.getState() == MinigameState.RUNNING || minigame.getState() == MinigameState.PAUSED) {
            minigame.cancel();
        }
    }
}
