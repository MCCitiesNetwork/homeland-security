package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Which case a buried clue belongs to, and who is searching it. Shared by the brushing progress,
 * read off block updates, and the brushing completion, read off the block changing.
 */
final class BrushableSearches {

    private final @NotNull Supplier<MinigameManager> minigameManager;

    BrushableSearches(@NotNull Supplier<MinigameManager> minigameManager) {
        this.minigameManager = minigameManager;
    }

    /**
     * The investigation whose crime scene owns this clue. The clue names its case; the scene is
     * asked as well, because a clue moved to a new spot is replaced there and the old one is no
     * longer the scene's.
     */
    @NotNull Optional<Investigation<?, ?>> owningInvestigation(@NotNull PacketBrushableAdapter adapter) {
        return adapter.investigation()
                .filter(inv -> inv.crimeScene()
                        .filter(MurderCrimeScene.class::isInstance)
                        .map(MurderCrimeScene.class::cast)
                        .map(scene -> scene.isBrushable(adapter))
                        .orElse(false));
    }

    /**
     * The player searching this investigation, if a search of it is running or paused.
     */
    @NotNull Optional<Player> searcher(@NotNull Investigation<?, ?> investigation) {
        return MurderClueCaptureMinigame.activeFor(minigameManager.get(), investigation)
                .map(MurderClueCaptureMinigame::player);
    }

    /**
     * The one player who may brush this clue out: whoever plays the search of its case. Nobody, when
     * no search of it is running, and nobody while staff have it paused
     * ({@link MurderClueCaptureMinigame#isPlayable}).
     */
    @NotNull Optional<Player> brusherOf(@NotNull PacketBrushableAdapter adapter) {
        return searchOf(adapter)
                .filter(MurderClueCaptureMinigame::isPlayable)
                .map(MurderClueCaptureMinigame::player);
    }

    /** The search of this clue's case, if there is one, running or paused. */
    @NotNull Optional<MurderClueCaptureMinigame> searchOf(@NotNull PacketBrushableAdapter adapter) {
        return owningInvestigation(adapter)
                .flatMap(investigation -> MurderClueCaptureMinigame.activeFor(minigameManager.get(), investigation));
    }
}
