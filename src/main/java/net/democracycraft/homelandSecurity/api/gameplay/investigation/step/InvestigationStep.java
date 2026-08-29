package net.democracycraft.homelandSecurity.api.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * One step of the path a detective walks through an investigation: visit the scene, search it,
 * analyze the evidence, close the case.
 * <p>
 * Typed by the investigation it walks, the same way {@code CrimeScene<InvestigationType>} is: a
 * murder step is an {@code InvestigationStep<MurderInvestigation>} and receives the murder
 * investigation <em>as</em> a murder investigation, so its completion rules read murder-specific
 * state without casting, and a step written for one kind of investigation cannot be handed another.
 * <p>
 * A step is a stateless rule, not a record: it holds no per-detective data, and answers every
 * question from the investigation and the systems that already track what happened — the same shape
 * as the eligibility checks, so nothing has to be kept in sync. What a step <em>is</em> comes in
 * layers, the way a corpse and an item are both clues: this interface is the identity, and
 * capability interfaces like {@link LocationStep} add what some steps have and others do not. A
 * renderer asks {@code instanceof} for the capabilities it knows how to draw.
 * <p>
 * All of a step's text lives in the steps configuration, keyed by {@link #getStepKey()}; the step
 * itself only supplies data, through {@link #getStepInfo}.
 *
 * @param <InvestigationType> the kind of investigation this step belongs to
 */
public interface InvestigationStep<InvestigationType extends Investigation<?, ?>> extends KeyedDescribable {

    /**
     * The stable identifier this step's configurable texts are keyed by, e.g. {@code visit-scene}.
     *
     * @return the step key
     */
    @NotNull String getStepKey();

    /**
     * Where this step sits in the investigation's sequence, 1-based.
     *
     * @return the step's position
     */
    int getOrder();

    /**
     * How many steps the sequence this step belongs to has.
     *
     * @return the sequence length
     */
    int getTotalSteps();

    /**
     * Whether this detective is done with this step on this investigation.
     * <p>
     * Asynchronous because some steps answer from the progress ledger; steps that answer from
     * in-memory state return an already-completed future. Never block on this from the main thread.
     *
     * @param detective     the detective being asked about
     * @param investigation the investigation the step belongs to
     * @return a future resolving to whether the step is complete
     */
    @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull InvestigationType investigation);

    /**
     * What matters about this step right now: the data its configured templates render.
     * <p>
     * Synchronous and cheap — it is read on every action bar tick.
     *
     * @param detective     the detective the info is for
     * @param investigation the investigation the step belongs to
     * @return the step's current data as placeholders
     */
    @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull InvestigationType investigation);
}
