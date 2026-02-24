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

        Minigame minigame = plugin.getMinigameManager().getMinigameByPlayer(player);
        if (minigame == null) {
            return;
        }

        if (minigame instanceof MurderClueCaptureMinigame clueMinigame) {
            for (Clue<?> clue : clueMinigame.getTrackedEntities()) {
                if (clue.getLocation().equals(event.getLocation())) {
                    clueMinigame.collectClue(clue);
                    break;
                }
            }
        }
    }
}
