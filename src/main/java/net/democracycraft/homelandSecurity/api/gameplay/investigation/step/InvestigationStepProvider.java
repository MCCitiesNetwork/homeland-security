package net.democracycraft.homelandSecurity.api.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Supplies the step sequence of one kind of investigation.
 * <p>
 * The step system itself does not know what a murder investigation's path looks like — a provider
 * does, and a future investigation type joins the system by registering its own provider rather
 * than by touching the manager. Dispatch is by investigation class, the same way
 * {@code InvestigationManager#getInvestigationsByType} and the tool registry's event-class lookup
 * work: the manager matches {@link #getInvestigationType()} against the live investigation and
 * hands it over already typed.
 *
 * @param <InvestigationType> the kind of investigation this provider knows
 */
public interface InvestigationStepProvider<InvestigationType extends Investigation<?, ?>> {

    /**
     * The investigation class this provider supplies steps for. Subtypes are covered too: a
     * provider registered for {@code MurderInvestigation} serves anything assignable to it.
     *
     * @return the supported investigation class
     */
    @NotNull Class<InvestigationType> getInvestigationType();

    /**
     * The investigation's steps, ordered first to last.
     *
     * @param investigation the investigation to get the sequence for
     * @return the steps in walking order
     */
    @NotNull List<InvestigationStep<InvestigationType>> getSteps(@NotNull InvestigationType investigation);
}
