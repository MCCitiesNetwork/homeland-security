package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.events.clue.ClueBrushEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Listener that handles clue brush events.
 * Awards progress to detectives when they brush clues from crime scenes.
 */
public class ClueBrushListener implements Listener {

    private final HomelandSecurity plugin;

    public ClueBrushListener(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onClueBrush(@NotNull ClueBrushEvent event) {
        Player player = event.getPlayer();
        Investigation<?, ?> investigation = event.getInvestigation();

        // Award progress for brushing the clue
        plugin.getInvestigationAccessHelper().awardBrushClue(player, investigation);

        // Save the updated progress to database
        plugin.getInvestigationManager().saveInDatabase(investigation);
    }
}
