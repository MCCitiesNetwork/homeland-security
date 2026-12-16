package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepChangedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.ProcessingGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

/**
 * The event the step manager fires for a step that moved, by what the detective was on before, and
 * when a track takes the step bar's place.
 */
class DetectiveStepManagerImpTest {

    private static final UUID CASE_ID = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000b1");

    private final Player detective = Mockito.mock(Player.class);
    private final Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
    private final InvestigationStep<?> first = Mockito.mock(InvestigationStep.class);
    private final InvestigationStep<?> second = Mockito.mock(InvestigationStep.class);

    @Test
    @DisplayName("no previous step is a first resolution")
    void noPreviousStepIsAStart() {
        Optional<DetectiveStepChangedEvent> event = DetectiveStepManagerImp.changeEvent(detective, investigation,
                new DetectiveStepManagerImp.CachedStep(CASE_ID), new DetectiveStepManagerImp.CachedStep(CASE_ID, second));

        Assertions.assertThat(event).hasValueSatisfying(fired -> {
            Assertions.assertThat(fired.previousStep()).isEmpty();
            Assertions.assertThat(fired.currentStep()).containsSame(second);
            Assertions.assertThat(fired.detective()).isSameAs(detective);
            Assertions.assertThat(fired.investigation()).isSameAs(investigation);
        });
    }

    @Test
    @DisplayName("a step on each side is a move")
    void aStepOnEachSideIsAMove() {
        Optional<DetectiveStepChangedEvent> event = DetectiveStepManagerImp.changeEvent(detective, investigation,
                new DetectiveStepManagerImp.CachedStep(CASE_ID, first), new DetectiveStepManagerImp.CachedStep(CASE_ID, second));

        Assertions.assertThat(event).hasValueSatisfying(fired -> {
            Assertions.assertThat(fired.previousStep()).containsSame(first);
            Assertions.assertThat(fired.currentStep()).containsSame(second);
        });
    }

    @Test
    @DisplayName("no step left is a finish")
    void noStepLeftIsAFinish() {
        Optional<DetectiveStepChangedEvent> event = DetectiveStepManagerImp.changeEvent(detective, investigation,
                new DetectiveStepManagerImp.CachedStep(CASE_ID, first), new DetectiveStepManagerImp.CachedStep(CASE_ID));

        Assertions.assertThat(event).hasValueSatisfying(fired -> {
            Assertions.assertThat(fired.previousStep()).containsSame(first);
            Assertions.assertThat(fired.currentStep()).isEmpty();
        });
    }

    @Test
    @DisplayName("no step on either side fires nothing")
    void noStepOnEitherSideFiresNothing() {
        Assertions.assertThat(DetectiveStepManagerImp.changeEvent(detective, investigation,
                new DetectiveStepManagerImp.CachedStep(CASE_ID), new DetectiveStepManagerImp.CachedStep(CASE_ID))).isEmpty();
    }

    @Test
    @DisplayName("a track held while its target is offline leaves the step bar to the steps, and one drawing takes it")
    void aWaitingTrackLeavesTheStepBar() {
        UUID detectiveId = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000d1");
        Mockito.when(detective.getUniqueId()).thenReturn(detectiveId);
        MinigameManager minigames = Mockito.mock(MinigameManager.class);
        Mockito.when(minigames.getMinigameByPlayer(detective)).thenReturn(Optional.empty());
        ProcessingGuideManager guides = Mockito.mock(ProcessingGuideManager.class);
        PlayerTrackingManager tracking = Mockito.mock(PlayerTrackingManager.class);
        Mockito.when(tracking.isTracking(detectiveId)).thenReturn(true);
        Mockito.when(tracking.isDrawing(detectiveId)).thenReturn(false);
        DetectiveStepManagerImp steps = new DetectiveStepManagerImp(Mockito.mock(Plugin.class), () -> {
            throw new AssertionError("not read");
        }, () -> minigames, () -> guides, () -> tracking, () -> {
            throw new AssertionError("not read");
        }, () -> true, () -> {
            throw new AssertionError("not read");
        }, () -> {
            throw new AssertionError("not read");
        });

        Assertions.assertThat(steps.actionBarOwnedElsewhere(detective)).isFalse();

        Mockito.when(tracking.isDrawing(detectiveId)).thenReturn(true);
        Assertions.assertThat(steps.actionBarOwnedElsewhere(detective)).isTrue();
    }
}
