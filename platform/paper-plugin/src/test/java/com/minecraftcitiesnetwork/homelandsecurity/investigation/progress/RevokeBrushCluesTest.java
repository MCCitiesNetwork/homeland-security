package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A clue taken back takes its brushing share off. A case whose search was won can never be searched
 * again, so a take-back there only took points off, and could lock a section the detective had
 * already opened.
 */
class RevokeBrushCluesTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");
    private static final UUID TOOTH = UUID.fromString("c1000000-0000-4000-8000-000000000001");

    private final InvestigationProgressManager progress = Mockito.mock(InvestigationProgressManager.class);
    private final InvestigationProgressSettings settings = Mockito.mock(InvestigationProgressSettings.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final InvestigationAccessHelper access = new InvestigationAccessHelper(
            Mockito.mock(Plugin.class), () -> settings, () -> null, () -> progress, () -> null);

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = {"SEARCHED", "SOLVED"})
    @DisplayName("A case whose search was won takes nothing back")
    void aWonCaseTakesNothingBack(InvestigationStatus status) {
        Mockito.when(investigation.status()).thenReturn(status);
        Mockito.when(investigation.getDetectiveProgress(Players.ALICE)).thenReturn(100);

        Assertions.assertThat(access.revokeBrushClues(Players.ALICE, investigation, Set.of(TOOTH)).join()).isEqualTo(100);

        Mockito.verifyNoInteractions(progress);
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = {"OPEN", "REPORTED"})
    @DisplayName("A case still to be searched takes the clue back")
    void aCaseStillToSearchTakesItBack(InvestigationStatus status) {
        Mockito.when(investigation.status()).thenReturn(status);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.doReturn(List.of()).when(investigation).clues();
        Mockito.when(settings.calculateClueBrushAward(ArgumentMatchers.anyInt())).thenReturn(8);
        Mockito.when(progress.takeBackClues(CASE, Players.ALICE, Set.of(TOOTH), 8, "clue_taken_back"))
                .thenReturn(CompletableFuture.completedFuture(1));

        access.revokeBrushClues(Players.ALICE, investigation, Set.of(TOOTH)).join();

        Mockito.verify(progress).takeBackClues(CASE, Players.ALICE, Set.of(TOOTH), 8, "clue_taken_back");
    }
}
