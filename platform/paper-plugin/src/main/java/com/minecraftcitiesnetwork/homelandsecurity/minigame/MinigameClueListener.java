package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import java.util.logging.Logger;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.BrushableClueRevealEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Listener that connects brushable clue reveals to active minigames.
 */
public final class MinigameClueListener implements Listener {

    private final @NotNull Logger logger;
    private final @NotNull Supplier<MinigameManager> minigameManager;

    public MinigameClueListener(@NotNull Logger logger, @NotNull Supplier<MinigameManager> minigameManager) {
        this.logger = logger;
        this.minigameManager = minigameManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBrushableClueReveal(@NotNull BrushableClueRevealEvent event) {
        Player player = event.player();

        // A clue reveal is an ordinary step of a search that fires several times per minigame; the
        // only thing worth a line is the one outcome that should never happen.
        Optional<Minigame> minigame = minigameManager.get().getMinigameByPlayer(player);
        if (minigame.isEmpty() || !(minigame.orElseThrow() instanceof MurderClueCaptureMinigame clueMinigame)) {
            return;
        }

        Optional<Clue<?>> clueOpt = event.clue();
        if (clueOpt.isEmpty()) {
            return;
        }

        Clue<?> revealedClue = clueOpt.get();
        for (Clue<?> trackedClue : clueMinigame.trackedEntities()) {
            if (trackedClue.uniqueIdentifier().equals(revealedClue.uniqueIdentifier())) {
                clueMinigame.collectClue(trackedClue);
                return;
            }
        }

        StyledLog.warn(logger, "Minigame",
                "Brushed clue " + revealedClue.uniqueIdentifier() + " is not tracked by " + player.getName()
                        + "'s search, so it does not count towards it.");
    }
}
