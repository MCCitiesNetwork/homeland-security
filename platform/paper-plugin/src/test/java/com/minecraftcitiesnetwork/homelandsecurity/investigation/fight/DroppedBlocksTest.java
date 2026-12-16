package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

/** Whose an anvil or a dripstone is when it starts to fall: whoever made it fall, just before, in that column. */
class DroppedBlocksTest {

    private final AtomicLong tick = new AtomicLong(48_211L);
    private final DroppedBlocks dropped = new DroppedBlocks(tick::get);

    @Test
    @DisplayName("a block that starts to fall a few ticks after a player touched its column is theirs")
    void aBlockFallingJustAfterIsTheirs() {
        dropped.touched(Players.OVERWORLD, 12, -7, Players.ALICE);
        tick.addAndGet(DroppedBlocks.FALLS_WITHIN_TICKS);

        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, 12, -7)).contains(Players.ALICE);
    }

    @Test
    @DisplayName("one that starts to fall later is nobody's: something else dropped it")
    void aBlockFallingLaterIsNobodys() {
        dropped.touched(Players.OVERWORLD, 12, -7, Players.ALICE);
        tick.addAndGet(DroppedBlocks.FALLS_WITHIN_TICKS + 1);

        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, 12, -7)).isEmpty();
    }

    @Test
    @DisplayName("only the column touched, in the world it was touched in")
    void onlyThatColumn() {
        dropped.touched(Players.OVERWORLD, 12, -7, Players.ALICE);

        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, 12, -6)).isEmpty();
        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, 13, -7)).isEmpty();
        Assertions.assertThat(dropped.droppedBy(Players.NETHER, 12, -7)).isEmpty();
    }

    @Test
    @DisplayName("the last player to touch a column is the one it falls for")
    void theLastTouchCounts() {
        dropped.touched(Players.OVERWORLD, 12, -7, Players.ALICE);
        tick.incrementAndGet();
        dropped.touched(Players.OVERWORLD, 12, -7, Players.BOB);

        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, 12, -7)).contains(Players.BOB);
    }

    @Test
    @DisplayName("columns no longer in time are let go of once many are noted")
    void oldColumnsAreLetGo() {
        for (int x = 0; x < DroppedBlocks.MOST_COLUMNS; x++) {
            dropped.touched(Players.OVERWORLD, x, 0, Players.ALICE);
        }
        tick.addAndGet(DroppedBlocks.FALLS_WITHIN_TICKS + 1);
        dropped.touched(Players.OVERWORLD, -1, 0, Players.BOB);

        Assertions.assertThat(dropped.noted()).isEqualTo(1);
        Assertions.assertThat(dropped.droppedBy(Players.OVERWORLD, -1, 0)).contains(Players.BOB);
    }
}
