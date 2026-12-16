package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.BrushableClueRevealEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueBrushEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAnimator;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ClueItems;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.block.data.Brushable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A clue is found when it comes out of the ground. Credited at the first stroke, a detective who let
 * go of the brush halfway was paid for the clue and had it written down as brushed while it was
 * still buried.
 */
class BrushCompletionListenerTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");

    private final SearchedClue scene = new SearchedClue();
    private final Player detective = SearchedClue.player(Players.ALICE);
    private final Plugin plugin = Mockito.mock(Plugin.class);
    private final BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
    private final List<Event> published = new ArrayList<>();
    private BrushCompletionListener listener;

    @BeforeEach
    void setUp() {
        Server server = Mockito.mock(Server.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        BrushableAnimator animator = Mockito.mock(BrushableAnimator.class);
        Mockito.when(animator.isSpawned()).thenReturn(true);
        Mockito.when(scene.adapter.animator()).thenReturn(animator);
        listener = new BrushCompletionListener(plugin, () -> scene.minigames, () -> scene.brushables, published::add);
        scene.search(detective);
    }

    @Test
    @DisplayName("A stroke that only takes dust off credits nothing")
    void strokeFindsNothing() {
        Brushable halfway = Mockito.mock(Brushable.class);
        Mockito.when(halfway.getDusted()).thenReturn(2);
        // The event hands out a copy of the new state.
        Mockito.when(halfway.clone()).thenReturn(halfway);

        listener.onBrushingChangesBlock(new EntityChangeBlockEvent(detective, scene.block, halfway));

        Mockito.verifyNoInteractions(scheduler);
        Assertions.assertThat(published).isEmpty();
    }

    @Test
    @DisplayName("Brushed out, the clue is credited to the searcher and then counted, on the next tick")
    void brushedOut() {
        listener.found(scene.adapter, new Location(scene.world, 12, 64, -7));
        Assertions.assertThat(published).isEmpty();

        nextTick();

        Assertions.assertThat(published).hasSize(2);
        Assertions.assertThat(published.get(0)).isInstanceOfSatisfying(ClueBrushEvent.class, event -> {
            Assertions.assertThat(event.player()).isSameAs(detective);
            Assertions.assertThat(event.clue()).isSameAs(scene.clue);
            Assertions.assertThat(event.investigation()).isSameAs(scene.investigation);
        });
        Assertions.assertThat(published.get(1)).isInstanceOfSatisfying(BrushableClueRevealEvent.class,
                event -> Assertions.assertThat(event.player()).isSameAs(detective));
        Mockito.verify(scene.brushables).removeAdapter(scene.adapter);
    }

    @Test
    @DisplayName("A search that ended in the tick between the find and the pay pays nothing and counts nothing")
    void searchEndedBeforeThePay() {
        listener.found(scene.adapter, new Location(scene.world, 12, 64, -7));

        scene.endSearches();
        nextTick();

        Assertions.assertThat(published).isEmpty();
        Mockito.verify(scene.brushables).removeAdapter(scene.adapter);
    }

    @Test
    @DisplayName("Paused in the tick between the find and the pay, the clue that already dropped is still paid and counted")
    void pausedBeforeThePay() {
        listener.found(scene.adapter, new Location(scene.world, 12, 64, -7));

        scene.pauseSearches();
        nextTick();

        Assertions.assertThat(published).hasSize(2);
    }

    @Test
    @DisplayName("The item that drops is the searcher's to pick up, and nobody else's")
    void dropGoesToTheSearcher() {
        listener.found(scene.adapter, new Location(scene.world, 12, 64, -7));
        ItemStack stack = ClueItems.of(scene.clueId, CASE);
        Item drop = ClueItems.lying(stack);

        listener.onClueDropped(new ItemSpawnEvent(drop));

        Mockito.verify(drop).setOwner(Players.ALICE);
        // And the item names them, so its loss is charged to them wherever it goes.
        Mockito.verify(stack).editPersistentDataContainer(ArgumentMatchers.any());
        Mockito.verify(drop).setItemStack(stack);
    }

    @Test
    @DisplayName("Once the tick is over, no other item is claimed for the searcher")
    void onlyThatTick() {
        listener.found(scene.adapter, new Location(scene.world, 12, 64, -7));
        nextTick();
        Item drop = ClueItems.lying(ClueItems.of(scene.clueId, CASE));

        listener.onClueDropped(new ItemSpawnEvent(drop));

        Mockito.verify(drop, Mockito.never()).setOwner(ArgumentMatchers.any());
    }

    private void nextTick() {
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(scheduler).runTask(ArgumentMatchers.eq(plugin), task.capture());
        task.getValue().run();
    }

}
