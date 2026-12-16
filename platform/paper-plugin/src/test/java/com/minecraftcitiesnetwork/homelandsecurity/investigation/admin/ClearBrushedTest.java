package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Staff clear what a detective brushed out of a case, so a detective whose clue item went in a way the
 * server never reported can search again, instead of being told for good to bring an item that is gone.
 */
class ClearBrushedTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");
    private static final UUID TOOTH = UUID.fromString("c1000000-0000-4000-8000-000000000001");
    private static final UUID FUR = UUID.fromString("c1000000-0000-4000-8000-000000000002");
    private static final UUID CORPSE = UUID.fromString("c1000000-0000-4000-8000-0000000000c0");

    private final InvestigationHost host = Mockito.mock(InvestigationHost.class);
    private final MinigameManager minigames = Mockito.mock(MinigameManager.class);
    private final InvestigationProgressManager progress = Mockito.mock(InvestigationProgressManager.class);
    private final InvestigationAccessHelper access = Mockito.mock(InvestigationAccessHelper.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);

    @BeforeEach
    void setUp() {
        Mockito.when(host.minigameManager()).thenReturn(minigames);
        Mockito.when(host.investigationProgressManager()).thenReturn(progress);
        Mockito.when(host.investigationAccessHelper()).thenReturn(access);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(CORPSE);
        Mockito.doReturn(List.of(corpse, clue(TOOTH), clue(FUR))).when(investigation).clues();
        // Alice brushed out the corpse, the tooth and the fur, and analysed the fur.
        Mockito.when(progress.listSessionsByInvestigation(CASE)).thenReturn(CompletableFuture.completedFuture(List.of(
                new InvestigationProgressSessionDto(UUID.fromString("5e550000-0000-4000-8000-000000000001"), CASE, Players.ALICE,
                        30, 3, Set.of(CORPSE, TOOTH, FUR), Set.of(FUR), "RUNNING", 1_700_000_000_000L, 1_700_000_100_000L,
                        OptionalLong.empty()))));
        Mockito.when(access.revokeBrushClues(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any()))
                .thenReturn(CompletableFuture.completedFuture(22));
    }

    @Test
    @DisplayName("Clears the item clues brushed out and not analysed, never the corpse")
    void clearsWhatIsStillOwed() {
        CaseAdministration.ClearedBrushing cleared = new CaseAdministration(host).clearBrushed(investigation, Players.ALICE).join();

        Assertions.assertThat(cleared).isEqualTo(new CaseAdministration.ClearedBrushing(CaseAdministration.BrushingCleared.CLEARED, 1));
        Mockito.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(TOOTH));
    }

    @Test
    @DisplayName("A detective with nothing brushed out has nothing cleared")
    void nothingBrushed() {
        CaseAdministration.ClearedBrushing cleared = new CaseAdministration(host).clearBrushed(investigation, Players.BOB).join();

        Assertions.assertThat(cleared.result()).isEqualTo(CaseAdministration.BrushingCleared.NOTHING_BRUSHED);
        Mockito.verifyNoInteractions(access);
    }

    @Test
    @DisplayName("Refused while a search of the case runs, since it counts what was brushed out")
    void refusedWhileSearched() {
        MurderClueCaptureMinigame running = Mockito.mock(MurderClueCaptureMinigame.class);
        Mockito.when(running.investigation()).thenReturn(investigation);
        Mockito.when(minigames.allMinigames()).thenReturn(List.<Minigame>of(running));

        CaseAdministration.ClearedBrushing cleared = new CaseAdministration(host).clearBrushed(investigation, Players.ALICE).join();

        Assertions.assertThat(cleared.result()).isEqualTo(CaseAdministration.BrushingCleared.SEARCH_RUNNING);
        Mockito.verifyNoInteractions(access);
    }

    @Test
    @DisplayName("Refused once the search was won")
    void refusedOnceWon() {
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.SEARCHED);

        CaseAdministration.ClearedBrushing cleared = new CaseAdministration(host).clearBrushed(investigation, Players.ALICE).join();

        Assertions.assertThat(cleared.result()).isEqualTo(CaseAdministration.BrushingCleared.SEARCH_WON);
        Mockito.verifyNoInteractions(access);
    }

    private static ItemClue clue(UUID id) {
        ItemClue clue = Mockito.mock(ItemClue.class);
        Mockito.when(clue.uniqueIdentifier()).thenReturn(id);
        return clue;
    }
}
