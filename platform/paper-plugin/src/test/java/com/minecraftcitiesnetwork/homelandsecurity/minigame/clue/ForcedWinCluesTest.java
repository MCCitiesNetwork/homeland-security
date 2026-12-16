package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

class ForcedWinCluesTest {

    // Every clue a search tracks is an item clue, so the cases are built as one.
    private static Clue<?> clue(String id) {
        ItemClue clue = Mockito.mock(ItemClue.class);
        Mockito.when(clue.uniqueIdentifier()).thenReturn(UUID.fromString(id));
        return clue;
    }

    private static PacketBrushableAdapter adapter(boolean revealed, Optional<Clue<?>> clue) {
        PacketBrushableAdapter adapter = Mockito.mock(PacketBrushableAdapter.class);
        Mockito.when(adapter.isRevealed()).thenReturn(revealed);
        Mockito.when(adapter.clue()).thenReturn(clue);
        return adapter;
    }

    private static final Clue<?> BURIED = clue("1f0b5c2a-0001-4000-8000-000000000001");
    private static final Clue<?> BEING_BRUSHED = clue("1f0b5c2a-0002-4000-8000-000000000002");
    private static final Clue<?> FOUND = clue("1f0b5c2a-0003-4000-8000-000000000003");

    @Test
    void handsOverOnlyTheCluesNobodyHasAndNothingIsBrushingOut() {
        List<Clue<?>> owed = ForcedWinClues.owed(
                List.of(BURIED, BEING_BRUSHED, FOUND),
                clue -> clue == FOUND,
                Set.of(BEING_BRUSHED.uniqueIdentifier()));

        Assertions.assertThat(owed).containsExactly(BURIED);
    }

    @Test
    void handsOverEveryUncollectedClueWhenNoneIsRevealed() {
        List<Clue<?>> owed = ForcedWinClues.owed(List.of(BURIED, BEING_BRUSHED), clue -> false, Set.of());

        Assertions.assertThat(owed).containsExactly(BURIED, BEING_BRUSHED);
    }

    @Test
    void aRevealedBlockNamesItsClue() {
        List<BrushableAdapter> adapters = List.of(
                adapter(false, Optional.of(BURIED)),
                adapter(true, Optional.of(BEING_BRUSHED)));

        Assertions.assertThat(ForcedWinClues.revealedClueIds(adapters))
                .containsExactly(BEING_BRUSHED.uniqueIdentifier());
    }

    @Test
    void aRevealedBlockWithNoClueNamesNothing() {
        List<BrushableAdapter> adapters = List.of(adapter(true, Optional.empty()));

        Assertions.assertThat(ForcedWinClues.revealedClueIds(adapters)).isEmpty();
    }

    @Test
    void aBlockThatIsNotAPacketBrushableIsPassedOver() {
        List<BrushableAdapter> adapters = List.of(Mockito.mock(BrushableAdapter.class));

        Assertions.assertThat(ForcedWinClues.revealedClueIds(adapters)).isEmpty();
    }
}
