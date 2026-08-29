package net.democracycraft.homelandSecurity.api.gameplay.engine.events.step;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Fired when the step a detective is on changes: they finished one and moved to the next, or
 * finished the last one.
 * <p>
 * Fired by the step manager when it detects the change, which happens on its refresh cadence —
 * shortly after the completing action, not atomically with it.
 */
public class DetectiveStepChangedEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @Nullable InvestigationStep<?> previousStep;
    private final @Nullable InvestigationStep<?> currentStep;

    /**
     * @param detective     the detective whose step changed
     * @param investigation the investigation the steps belong to
     * @param previousStep  the step they were on, or null when this is the first resolution
     * @param currentStep   the step they are on now, or null when every step is complete
     */
    public DetectiveStepChangedEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @Nullable InvestigationStep<?> previousStep,
            @Nullable InvestigationStep<?> currentStep
    ) {
        super(detective);
        this.investigation = investigation;
        this.previousStep = previousStep;
        this.currentStep = currentStep;
    }

    public @NotNull Player getDetective() {
        return player;
    }

    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    /**
     * @return the step the detective was on, empty when this is the first resolution
     */
    public @NotNull Optional<InvestigationStep<?>> getPreviousStep() {
        return Optional.ofNullable(previousStep);
    }

    /**
     * @return the step the detective is on now, empty when every step is complete
     */
    public @NotNull Optional<InvestigationStep<?>> getCurrentStep() {
        return Optional.ofNullable(currentStep);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
