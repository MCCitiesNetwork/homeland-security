package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * A clue's block stays as it was buried until its searcher brushes it out. Anybody else could brush
 * it out and keep it, with the detective told they had recovered it, and anybody could dig it up
 * with a pickaxe and lose it for the rest of the search.
 */
class BrushableIntegrityListenerTest {

    private final SearchedClue scene = new SearchedClue();
    private final BrushableIntegrityListener listener =
            new BrushableIntegrityListener(() -> scene.brushables, () -> scene.minigames);
    private final Player detective = SearchedClue.player(Players.ALICE);
    private final Player passer = SearchedClue.player(Players.BOB);

    @Test
    @DisplayName("The searcher's stroke stands")
    void searcherBrushes() {
        scene.search(detective);

        Assertions.assertThat(stroke(detective).isCancelled()).isFalse();
    }

    @Test
    @DisplayName("Anybody else's stroke is undone, a second detective on the case included")
    void othersDoNot() {
        scene.search(detective);

        Assertions.assertThat(stroke(passer).isCancelled()).isTrue();
    }

    @Test
    @DisplayName("The last stroke, which drops the item, is refused to anybody else as well")
    void lastStroke() {
        scene.search(detective);
        EntityChangeBlockEvent out = new EntityChangeBlockEvent(passer, scene.block, Mockito.mock(BlockData.class));

        listener.onBrushStroke(out);

        Assertions.assertThat(out.isCancelled()).isTrue();
    }

    @Test
    @DisplayName("With no search of the case running, nobody brushes its clue")
    void noSearch() {
        Assertions.assertThat(stroke(detective).isCancelled()).isTrue();
    }

    @Test
    @DisplayName("While staff have the search paused, not even the searcher's stroke stands")
    void pausedSearch() {
        scene.search(detective);
        scene.pauseSearches();

        Assertions.assertThat(stroke(detective).isCancelled()).isTrue();
    }

    @Test
    @DisplayName("A block that is no clue is left to vanilla")
    void notAClue() {
        Block other = Mockito.mock(Block.class);
        Mockito.when(other.getWorld()).thenReturn(scene.world);
        Mockito.when(other.getType()).thenReturn(Material.SUSPICIOUS_SAND);
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(passer, other, Mockito.mock(Brushable.class));

        listener.onBrushStroke(event);

        Assertions.assertThat(event.isCancelled()).isFalse();
    }

    @Test
    @DisplayName("Anybody else's right-click with a brush does not start brushing")
    void othersCannotStart() {
        scene.search(detective);

        Assertions.assertThat(rightClick(passer).useItemInHand()).isEqualTo(Event.Result.DENY);
        Assertions.assertThat(rightClick(detective).useItemInHand()).isNotEqualTo(Event.Result.DENY);
    }

    @Test
    @DisplayName("Nobody breaks a clue's block, the searcher included")
    void nobodyBreaksIt() {
        scene.search(detective);

        BlockBreakEvent byPasser = new BlockBreakEvent(scene.block, passer);
        BlockBreakEvent byDetective = new BlockBreakEvent(scene.block, detective);
        listener.onBreak(byPasser);
        listener.onBreak(byDetective);

        Assertions.assertThat(byPasser.isCancelled()).isTrue();
        Assertions.assertThat(byDetective.isCancelled()).isTrue();
    }

    private EntityChangeBlockEvent stroke(Player brusher) {
        Brushable next = Mockito.mock(Brushable.class);
        Mockito.when(next.getDusted()).thenReturn(2);
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(brusher, scene.block, next);
        listener.onBrushStroke(event);
        return event;
    }

    private PlayerInteractEvent rightClick(Player player) {
        ItemStack brush = Mockito.mock(ItemStack.class);
        Mockito.when(brush.getType()).thenReturn(Material.BRUSH);
        PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, brush, scene.block,
                BlockFace.UP, EquipmentSlot.HAND);
        listener.onBrushStart(event);
        return event;
    }
}
