package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import org.assertj.core.api.Assertions;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * Dropping a case is done once it is back in the reports queue with nobody on it. What follows -
 * closing the sessions, re-issuing the report - logs its own failure, so no caller shows a dropped
 * case as a failure or logs it a second time.
 */
class InvestigationLifecycleServiceTest {

    private final UUID caseId = UUID.fromString("00000000-0000-0000-0000-0000000000b2");
    private final Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
    private final InvestigationProgressManager progress = Mockito.mock(InvestigationProgressManager.class);
    private final MinigameManager minigames = Mockito.mock(MinigameManager.class);
    private final DetectiveNotificationService notifications = Mockito.mock(DetectiveNotificationService.class);
    private final Loggers.Recorded log = Loggers.recording();
    private final InvestigationLifecycleService service = new InvestigationLifecycleService(
            Mockito.mock(Plugin.class), log.logger(), () -> Mockito.mock(EmergencyManager.class),
            () -> Mockito.mock(DetectiveStepManager.class), () -> Mockito.mock(CrimeSceneManager.class),
            () -> Mockito.mock(InvestigationAccessHelper.class), () -> minigames, () -> notifications, () -> progress);

    @Test
    void aReleaseWhoseSessionsCannotBeClosedStillDropsTheCaseAndLogsItOnce() {
        PoliceRole detective = Mockito.mock(PoliceRole.class);
        Mockito.when(detective.uniqueIdentifier()).thenReturn(Players.ALICE);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(caseId);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);
        Mockito.doReturn(List.of(detective)).when(investigation).detectives();
        Mockito.when(minigames.allMinigames()).thenReturn(List.of());
        Mockito.when(progress.listSessionsByInvestigation(caseId))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("the sessions could not be read")));

        service.releaseToReported(investigation, "a reason");

        Mockito.verify(investigation).removeDetective(Players.ALICE);
        Mockito.verify(investigation).setStatus(InvestigationStatus.REPORTED);
        Assertions.assertThat(log.messages(Level.SEVERE)).hasSize(1);
    }
}
