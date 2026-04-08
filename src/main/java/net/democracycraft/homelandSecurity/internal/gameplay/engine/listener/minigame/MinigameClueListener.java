package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.BrushableClueRevealEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.minigame.Minigame;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Listener that connects brushable clue reveals to active minigames.
 */
public class MinigameClueListener implements Listener {

    private final HomelandSecurity plugin;

    public MinigameClueListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBrushableClueReveal(@NotNull BrushableClueRevealEvent event) {
        Player player = event.getPlayer();

        plugin.getLogger().info("[MinigameClueListener] Received BrushableClueRevealEvent for player: " + player.getName());

        Minigame minigame = plugin.getMinigameManager().getMinigameByPlayer(player);
        if (minigame == null) {
            plugin.getLogger().info("[MinigameClueListener] No active minigame for player " + player.getName());
            return;
        }

        if (minigame instanceof MurderClueCaptureMinigame clueMinigame) {
            Optional<Clue<?>> clueOpt = event.getClue();
            plugin.getLogger().info("[MinigameClueListener] Got MurderClueCaptureMinigame, clue present: " + clueOpt.isPresent());
            if (clueOpt.isPresent()) {
                Clue<?> revealedClue = clueOpt.get();
                plugin.getLogger().info("[MinigameClueListener] Revealed clue UUID: " + revealedClue.getUniqueIdentifier());
                plugin.getLogger().info("[MinigameClueListener] Tracked entities count: " + clueMinigame.getTrackedEntities().size());
                // Check if this clue is being tracked by the minigame
                boolean found = false;
                for (Clue<?> trackedClue : clueMinigame.getTrackedEntities()) {
                    plugin.getLogger().info("[MinigameClueListener] Comparing with tracked clue: " + trackedClue.getUniqueIdentifier());
                    if (trackedClue.getUniqueIdentifier().equals(revealedClue.getUniqueIdentifier())) {
                        clueMinigame.collectClue(trackedClue);
                        plugin.getLogger().info("[MinigameClueListener] Clue collected successfully!");
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    plugin.getLogger().warning("[MinigameClueListener] Revealed clue not found in tracked entities!");
                }
            }
        } else {
            plugin.getLogger().info("[MinigameClueListener] Minigame is not MurderClueCaptureMinigame: " + minigame.getClass().getSimpleName());
        }
    }
}
