package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ClueItems;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.bukkit.entity.Item;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A clue whose item the world destroyed is buried again by the next search. Left counted as found,
 * a clue that burnt or despawned was never placed again, and a case whose every clue went that way
 * was searched with no evidence to show for it.
 */
class ClueItemLossListenerTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");
    private static final UUID TOOTH = UUID.fromString("c1000000-0000-4000-8000-000000000001");

    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final InvestigationAccessHelper access = Mockito.mock(InvestigationAccessHelper.class);
    private final InvestigationProgressManager progress = Mockito.mock(InvestigationProgressManager.class);
    private final MinigameManager minigames = Mockito.mock(MinigameManager.class);
    private ClueItemLossListener listener;

    @BeforeEach
    void setUp() {
        InvestigationManager investigations = Mockito.mock(InvestigationManager.class);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);
        Mockito.doReturn(Optional.of(investigation)).when(investigations).getInvestigation(CASE);
        Mockito.when(access.revokeBrushClues(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
                .thenReturn(CompletableFuture.completedFuture(0));
        listener = new ClueItemLossListener(new LostClueItems(
                () -> investigations, new ClueTakeBacks(() -> progress, () -> access, () -> minigames)));
    }

    @Test
    @DisplayName("A tooth that came out for Bob is lost to Bob when it burns, whoever dropped it last")
    void aStampedItemIsLostToItsDetective() {
        Item item = ClueItems.lying(ClueItems.brushedBy(TOOTH, CASE, Players.BOB));
        Mockito.when(item.getThrower()).thenReturn(Players.ALICE);

        listener.onItemRemoved(new EntityRemoveEvent(item, EntityRemoveEvent.Cause.DEATH));

        Mockito.verify(access).revokeBrushClues(Players.BOB, investigation, Set.of(TOOTH));
        Mockito.verify(access, Mockito.never()).revokeBrushClues(ArgumentMatchers.eq(Players.ALICE), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = {"SEARCHED", "SOLVED"})
    @DisplayName("Once the case's search is won, a clue item that burns takes nothing back")
    void aWonCaseKeepsWhatItWasPaid(InvestigationStatus status) {
        Mockito.when(investigation.status()).thenReturn(status);

        listener.onItemRemoved(new EntityRemoveEvent(ClueItems.lying(ClueItems.brushedBy(TOOTH, CASE, Players.BOB)),
                EntityRemoveEvent.Cause.DESPAWN));
        listener.onItemRemoved(new EntityRemoveEvent(ClueItems.lying(ClueItems.of(TOOTH, CASE)), EntityRemoveEvent.Cause.DEATH));

        Mockito.verifyNoInteractions(access);
    }

    @Test
    @DisplayName("A clue item that burns while the case is searched is handed to the search, not taken back at once")
    void aLossDuringASearchGoesToTheSearch() {
        MurderClueCaptureMinigame running = Mockito.mock(MurderClueCaptureMinigame.class);
        Mockito.when(running.investigation()).thenReturn(investigation);
        Mockito.when(minigames.allMinigames()).thenReturn(List.<Minigame>of(running));

        listener.onItemRemoved(new EntityRemoveEvent(ClueItems.lying(ClueItems.brushedBy(TOOTH, CASE, Players.BOB)),
                EntityRemoveEvent.Cause.DEATH));

        Mockito.verify(running).clueItemLost(Players.BOB, TOOTH);
        Mockito.verifyNoInteractions(access);
    }

    @Test
    @DisplayName("An item that is no clue is passed over")
    void notAClue() {
        listener.onItemRemoved(new EntityRemoveEvent(ClueItems.lying(ClueItems.plain()), EntityRemoveEvent.Cause.DESPAWN));

        Mockito.verifyNoInteractions(access, progress);
    }

    @Test
    @DisplayName("A clue item that names nobody is none of ours: nobody is taken from, whoever dropped it")
    void anUnstampedItemIsPassedOver() {
        Item item = ClueItems.lying(ClueItems.of(TOOTH, CASE));
        Mockito.when(item.getThrower()).thenReturn(Players.ALICE);
        Mockito.when(item.getOwner()).thenReturn(Players.BOB);

        listener.onItemRemoved(new EntityRemoveEvent(item, EntityRemoveEvent.Cause.DEATH));

        Mockito.verifyNoInteractions(access);
    }

    @Test
    @DisplayName("Picked up, merged or unloaded with its chunk, the item still exists, and the clue stays found")
    void anItemThatStillExistsIsNotLost() {
        for (EntityRemoveEvent.Cause cause : List.of(EntityRemoveEvent.Cause.PICKUP, EntityRemoveEvent.Cause.MERGE,
                EntityRemoveEvent.Cause.UNLOAD, EntityRemoveEvent.Cause.PLUGIN)) {
            listener.onItemRemoved(new EntityRemoveEvent(ClueItems.lying(ClueItems.brushedBy(TOOTH, CASE, Players.ALICE)), cause));
        }

        Mockito.verifyNoInteractions(access);
    }
}
