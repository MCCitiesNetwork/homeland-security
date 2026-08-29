package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.minigame;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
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

        // A clue reveal is an ordinary step of a search that fires several times per minigame; the
        // only thing worth a line is the one outcome that should never happen.
        Minigame minigame = plugin.getMinigameManager().getMinigameByPlayer(player);
        if (!(minigame instanceof MurderClueCaptureMinigame clueMinigame)) {
            return;
        }

        Optional<Clue<?>> clueOpt = event.getClue();
        if (clueOpt.isEmpty()) {
            return;
        }

        Clue<?> revealedClue = clueOpt.get();
        for (Clue<?> trackedClue : clueMinigame.getTrackedEntities()) {
            if (trackedClue.getUniqueIdentifier().equals(revealedClue.getUniqueIdentifier())) {
                clueMinigame.collectClue(trackedClue);
                return;
            }
        }

        StyledLog.warn(plugin.getComponentLogger(), "Minigame",
                "Brushed clue " + revealedClue.getUniqueIdentifier() + " is not tracked by " + player.getName()
                        + "'s search, so it does not count towards it.");
    }
}
