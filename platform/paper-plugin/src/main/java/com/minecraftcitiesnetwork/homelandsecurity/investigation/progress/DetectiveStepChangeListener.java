package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.DetectiveNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepChangedEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;


/**
 * Tells a detective, once, when their step changes.
 * <p>
 * The step action bar refreshes several times a second and narrates the case continuously - the
 * current step, the distance to it, the clues recovered so far. What it cannot do is get noticed
 * when it changes: it simply starts saying something else. Chat used to announce progress instead,
 * once per award, which meant a scene with ten clues produced ten lines that told a detective
 * nothing they could act on while the one moment that mattered went by in silence.
 * <p>
 * This is the other half of that trade. Progress is left to the bar, and the transition gets a
 * single line and a sound - the sound being what actually makes someone look up.
 * <p>
 * {@link DetectiveStepChangedEvent} was already fired for this and had no listener.
 */
public final class DetectiveStepChangeListener implements Listener {

    private final @NotNull Supplier<DetectiveNotificationService> detectiveNotificationService;

    public DetectiveStepChangeListener(@NotNull Supplier<DetectiveNotificationService> detectiveNotificationService) {
        this.detectiveNotificationService = detectiveNotificationService;
    }

    @EventHandler
    public void onStepChanged(@NotNull DetectiveStepChangedEvent event) {
        // The first resolution has no previous step: the detective is being told where to start,
        // not that anything moved, and the action bar appears at the same moment anyway.
        event.previousStep().ifPresent(previous -> event.currentStep().ifPresentOrElse(
                current -> detectiveNotificationService.get().notifyStepChanged(
                        event.detective().getUniqueId(),
                        event.investigation(),
                        current.stepKey(),
                        current.name(),
                        previous.name()),
                () -> detectiveNotificationService.get().notifyAllStepsComplete(
                        event.detective().getUniqueId(),
                        event.investigation(),
                        previous.name())));
    }
}
