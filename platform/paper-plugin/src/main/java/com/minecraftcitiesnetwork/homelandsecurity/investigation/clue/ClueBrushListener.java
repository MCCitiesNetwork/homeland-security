package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueBrushEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Listener that handles clue brush events.
 * Awards progress to detectives when they brush clues from crime scenes.
 */
public final class ClueBrushListener implements Listener {

    private final @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper;
    private final @NotNull Supplier<InvestigationManager> investigationManager;

    public ClueBrushListener(@NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper,
            @NotNull Supplier<InvestigationManager> investigationManager) {
        this.investigationAccessHelper = investigationAccessHelper;
        this.investigationManager = investigationManager;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClueBrush(@NotNull ClueBrushEvent event) {
        Player player = event.player();
        Investigation<?, ?> investigation = event.investigation();
        Clue<?> clue = event.clue();

        // Award progress for brushing the clue
        investigationAccessHelper.get().awardBrushClue(player, investigation, clue);

        // Save the updated progress to database
        investigationManager.get().saveInDatabase(investigation);
    }
}
