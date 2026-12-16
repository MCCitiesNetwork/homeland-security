package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepChangedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

/** Which line a detective gets when their step changes, chosen from the two steps the event holds. */
class DetectiveStepChangeListenerTest {

    private static final UUID DETECTIVE_ID = UUID.fromString("0f3a1c2e-0000-4000-8000-0000000000a1");

    private final DetectiveNotificationService notifications = Mockito.mock(DetectiveNotificationService.class);
    private final Player detective = Mockito.mock(Player.class);
    private final Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
    private DetectiveStepChangeListener listener;

    @BeforeEach
    void setUp() {
        HomelandSecurity plugin = Mockito.mock(HomelandSecurity.class);
        Mockito.when(plugin.detectiveNotificationService()).thenReturn(notifications);
        Mockito.when(detective.getUniqueId()).thenReturn(DETECTIVE_ID);
        listener = new DetectiveStepChangeListener(plugin::detectiveNotificationService);
    }

    @Test
    @DisplayName("a first resolution has no previous step, so nothing is sent")
    void aFirstResolutionSendsNothing() {
        listener.onStepChanged(DetectiveStepChangedEvent.started(detective, investigation, step("visit-scene", "Visit the scene")));

        Mockito.verifyNoInteractions(notifications);
    }

    @Test
    @DisplayName("a move from one step to the next says the step changed")
    void aMoveSaysTheStepChanged() {
        InvestigationStep<?> previous = step("visit-scene", "Visit the scene");
        InvestigationStep<?> current = step("brush-clues", "Brush the clues");

        listener.onStepChanged(new DetectiveStepChangedEvent(detective, investigation, previous, current));

        Mockito.verify(notifications).notifyStepChanged(
                DETECTIVE_ID, investigation, "brush-clues", Component.text("Brush the clues"), Component.text("Visit the scene"));
        Mockito.verifyNoMoreInteractions(notifications);
    }

    @Test
    @DisplayName("finishing the last step says every step is complete")
    void finishingTheLastStepSaysAllComplete() {
        InvestigationStep<?> previous = step("solve", "Solve the case");

        listener.onStepChanged(DetectiveStepChangedEvent.finished(detective, investigation, previous));

        Mockito.verify(notifications).notifyAllStepsComplete(DETECTIVE_ID, investigation, Component.text("Solve the case"));
        Mockito.verifyNoMoreInteractions(notifications);
    }

    private static InvestigationStep<?> step(String key, String name) {
        InvestigationStep<?> step = Mockito.mock(InvestigationStep.class);
        Mockito.when(step.stepKey()).thenReturn(key);
        Mockito.when(step.name()).thenReturn(Component.text(name));
        return step;
    }
}
