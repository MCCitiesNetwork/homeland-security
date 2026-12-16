package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.github.retrooper.packetevents.util.Vector3i;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A clue buried in one block of a case's scene, and the searches running. The block is a clue's
 * while the manager has an adapter for it, as in production; {@link #search} starts a search of the
 * case for a detective.
 */
final class SearchedClue {

    final UUID clueId = UUID.fromString("5a1d0c3e-0000-4000-8000-00000000c1ee");
    final World world = Mockito.mock(World.class);
    final Block block = Mockito.mock(Block.class);
    final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    final MurderCrimeScene scene = Mockito.mock(MurderCrimeScene.class);
    final PacketBrushableAdapter adapter = Mockito.mock(PacketBrushableAdapter.class);
    final Clue<?> clue = Mockito.mock(Clue.class);
    final PacketBrushableManager brushables = Mockito.mock(PacketBrushableManager.class);
    final MinigameManager minigames = Mockito.mock(MinigameManager.class);
    private final List<Minigame> running = new ArrayList<>();

    SearchedClue() {
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        Mockito.when(block.getWorld()).thenReturn(world);
        Mockito.when(block.getX()).thenReturn(12);
        Mockito.when(block.getY()).thenReturn(64);
        Mockito.when(block.getZ()).thenReturn(-7);
        Mockito.when(block.getType()).thenReturn(Material.SUSPICIOUS_SAND);

        Mockito.when(investigation.uniqueIdentifier()).thenReturn(UUID.fromString("ca5e0000-0000-4000-8000-000000000001"));
        Mockito.doReturn(Optional.of(scene)).when(investigation).crimeScene();
        Mockito.when(scene.isBrushable(adapter)).thenReturn(true);

        Mockito.when(clue.uniqueIdentifier()).thenReturn(clueId);
        Mockito.doReturn(Optional.of(clue)).when(adapter).clue();
        Mockito.doReturn(Optional.of(investigation)).when(adapter).investigation();

        Mockito.when(brushables.getAdapter(ArgumentMatchers.eq(world), ArgumentMatchers.any(Vector3i.class)))
                .thenAnswer(call -> {
                    Vector3i at = call.getArgument(1);
                    return at.getX() == 12 && at.getY() == 64 && at.getZ() == -7 ? Optional.of(adapter) : Optional.empty();
                });
        Mockito.when(minigames.allMinigames()).thenReturn(running);
    }

    /** Starts a search of the clue's case for {@code detective}. */
    void search(@NotNull Player detective) {
        MurderClueCaptureMinigame search = Mockito.mock(MurderClueCaptureMinigame.class);
        Mockito.when(search.investigation()).thenReturn(investigation);
        Mockito.when(search.player()).thenReturn(detective);
        Mockito.when(search.state()).thenReturn(MinigameState.RUNNING);
        Mockito.when(search.isPlayable()).thenReturn(true);
        running.add(search);
    }

    /** Staff pause every search, as {@code /hs admin minigame} does. */
    void pauseSearches() {
        running.forEach(SearchedClue::pause);
    }

    private static void pause(Minigame search) {
        Mockito.when(search.state()).thenReturn(MinigameState.PAUSED);
        Mockito.when(((MurderClueCaptureMinigame) search).isPlayable()).thenReturn(false);
    }

    /** Ends every search: the clock ran out, or it was called off. */
    void endSearches() {
        running.clear();
    }

    /** A player, as the server would have them. */
    static @NotNull Player player(@NotNull UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        return player;
    }
}
