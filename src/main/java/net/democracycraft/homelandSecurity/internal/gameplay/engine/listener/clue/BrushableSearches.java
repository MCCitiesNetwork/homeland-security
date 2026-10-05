package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.clue;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.gameplay.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * Which case a buried clue belongs to, and who is searching it. Shared by the brushing progress,
 * read off block updates, and the brushing completion, read off the block changing.
 */
final class BrushableSearches {

    private final @NotNull HomelandSecurity plugin;

    BrushableSearches(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * The investigation whose crime scene owns this clue. The clue names its case; the scene is
     * asked as well, because a clue moved to a new spot is replaced there and the old one is no
     * longer the scene's.
     */
    @NotNull Optional<Investigation<?, ?>> owningInvestigation(@NotNull PacketBrushableAdapter adapter) {
        return adapter.getInvestigation()
                .filter(inv -> inv.getCrimeScene()
                        .filter(MurderCrimeScene.class::isInstance)
                        .map(MurderCrimeScene.class::cast)
                        .map(scene -> scene.isBrushable(adapter))
                        .orElse(false));
    }

    /**
     * The player running the clue search for this investigation, if one is running.
     */
    @NotNull Optional<Player> searcher(@NotNull Investigation<?, ?> investigation) {
        return plugin.getMinigameManager().getAllMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.getInvestigation().equals(investigation))
                .map(MurderClueCaptureMinigame::getPlayer)
                .findFirst();
    }
}
