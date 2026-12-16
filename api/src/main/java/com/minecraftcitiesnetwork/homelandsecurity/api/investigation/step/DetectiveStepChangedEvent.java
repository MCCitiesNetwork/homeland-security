package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Fired when the step a detective is on changes: they finished one and moved to the next, or
 * finished the last one.
 * <p>
 * Fired by the step manager when it detects the change, which happens on its refresh cadence —
 * shortly after the completing action, not atomically with it.
 */
public class DetectiveStepChangedEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull Steps steps;

    /** The two steps of a change; either is empty at the ends of a case. */
    private record Steps(
            @NotNull Optional<InvestigationStep<?>> previous,
            @NotNull Optional<InvestigationStep<?>> current
    ) {
    }

    /**
     * A detective who moved from one step to the next.
     *
     * @param detective     the detective whose step changed
     * @param investigation the investigation the steps belong to
     * @param previousStep  the step they were on
     * @param currentStep   the step they are on now
     */
    public DetectiveStepChangedEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStep<?> previousStep,
            @NotNull InvestigationStep<?> currentStep
    ) {
        this(detective, investigation, new Steps(Optional.of(previousStep), Optional.of(currentStep)));
    }

    private DetectiveStepChangedEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Steps steps
    ) {
        super(detective);
        this.investigation = investigation;
        this.steps = steps;
    }

    /**
     * The first resolution of a case: the detective has a step and had none before.
     *
     * @param detective     the detective whose step was resolved
     * @param investigation the investigation the steps belong to
     * @param currentStep   the step they are on now
     * @return the event
     */
    public static @NotNull DetectiveStepChangedEvent started(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStep<?> currentStep
    ) {
        return new DetectiveStepChangedEvent(detective, investigation, new Steps(Optional.empty(), Optional.of(currentStep)));
    }

    /**
     * A detective who finished the last step: every step is complete.
     *
     * @param detective     the detective whose steps are all done
     * @param investigation the investigation the steps belong to
     * @param previousStep  the step they were on
     * @return the event
     */
    public static @NotNull DetectiveStepChangedEvent finished(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStep<?> previousStep
    ) {
        return new DetectiveStepChangedEvent(detective, investigation, new Steps(Optional.of(previousStep), Optional.empty()));
    }

    public @NotNull Player detective() {
        return player;
    }

    public @NotNull Investigation<?, ?> investigation() {
        return investigation;
    }

    /**
     * @return the step the detective was on, empty when this is the first resolution
     */
    public @NotNull Optional<InvestigationStep<?>> previousStep() {
        return steps.previous();
    }

    /**
     * @return the step the detective is on now, empty when every step is complete
     */
    public @NotNull Optional<InvestigationStep<?>> currentStep() {
        return steps.current();
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
