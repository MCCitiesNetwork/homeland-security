package net.democracycraft.homelandSecurity.api.gameplay.replay;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayTimeline;
import org.jetbrains.annotations.NotNull;

/**
 * A replay of the events behind one investigation.
 * <p>
 * Each investigation type that can be replayed narrows this interface, exactly as
 * {@code CrimeScene} narrows over its investigation type: a new kind of case means a new replay
 * subtype, not a change here.
 *
 * @param <InvestigationType> the investigation this replay re-enacts
 */
public interface InvestigationReplay<InvestigationType extends Investigation<?, ?>> extends Replay {

    @NotNull InvestigationType getInvestigation();

    /** The timeline being played. Immutable once built. */
    @NotNull ReplayTimeline getTimeline();
}
