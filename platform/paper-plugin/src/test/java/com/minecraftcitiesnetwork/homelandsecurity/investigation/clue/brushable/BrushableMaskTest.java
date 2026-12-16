package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange.EncodedBlock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.OptionalInt;
import org.assertj.core.api.Assertions;


/**
 * A batched block update is how a search's clues reach the client when two of them share a chunk
 * section, which near a body is most of the time. Every entry on a clue has to leave showing the
 * block the clue stands in for, and every other entry has to leave exactly as it came.
 */
class BrushableMaskTest {

    private static final int SUSPICIOUS_SAND_ID = 3001;
    private static final int STONE_ID = 1;
    private static final int OAK_PLANKS_ID = 15;
    private static final int GRASS_BLOCK_ID = 9;
    private static final int DIRT_ID = 10;

    @Test
    @DisplayName("every clue in a batch is sent as the block it stands in for")
    void everyClueInABatchIsMasked() {
        Map<Vector3i, Integer> clues = Map.of(
                new Vector3i(-37, 64, 212), GRASS_BLOCK_ID,
                new Vector3i(-35, 66, 215), DIRT_ID
        );

        EncodedBlock firstClue = new EncodedBlock(SUSPICIOUS_SAND_ID, -37, 64, 212);
        EncodedBlock unrelated = new EncodedBlock(OAK_PLANKS_ID, -36, 65, 213);
        EncodedBlock secondClue = new EncodedBlock(SUSPICIOUS_SAND_ID, -35, 66, 215);

        var masked = BrushableMask.maskBatch(
                new EncodedBlock[]{firstClue, unrelated, secondClue},
                position -> clues.containsKey(position)
                        ? OptionalInt.of(clues.get(position))
                        : OptionalInt.empty());

        Assertions.assertThat(firstClue.getBlockId()).isEqualTo(GRASS_BLOCK_ID);
        Assertions.assertThat(secondClue.getBlockId()).isEqualTo(DIRT_ID);
        Assertions.assertThat(unrelated.getBlockId()).isEqualTo(OAK_PLANKS_ID);
        Assertions.assertThat(masked).containsExactly(new Vector3i(-37, 64, 212), new Vector3i(-35, 66, 215));
    }

    @Test
    @DisplayName("a batch that touches no clue is left alone")
    void aBatchWithNoClueIsUntouched() {
        EncodedBlock stone = new EncodedBlock(STONE_ID, 100, 70, -40);
        EncodedBlock planks = new EncodedBlock(OAK_PLANKS_ID, 101, 70, -40);

        var masked = BrushableMask.maskBatch(
                new EncodedBlock[]{stone, planks},
                position -> OptionalInt.empty());

        Assertions.assertThat(masked).isEmpty();
        Assertions.assertThat(stone.getBlockId()).isEqualTo(STONE_ID);
        Assertions.assertThat(planks.getBlockId()).isEqualTo(OAK_PLANKS_ID);
    }
}
