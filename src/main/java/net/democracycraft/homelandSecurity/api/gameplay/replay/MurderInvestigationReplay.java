package net.democracycraft.homelandSecurity.api.gameplay.replay;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;

/**
 * The replay of a murder case's fight: every participant re-enacted from the first attack to the
 * killing blow.
 * <p>
 * The death moment splits the timeline in two for the corpse: strictly before it the viewers see
 * the victim's actor and not the corpse; from it onward they see the corpse again. Crossing it in
 * either direction swaps the two.
 */
public interface MurderInvestigationReplay extends InvestigationReplay<MurderInvestigation> {

    /** Playhead time at which the victim dies - the killing blow's instant on the timeline. */
    long getDeathMomentMs();
}
