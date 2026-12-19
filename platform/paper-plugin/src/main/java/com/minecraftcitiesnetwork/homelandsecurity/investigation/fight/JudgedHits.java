package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Told of each hit somebody answers for, as the recorder judges it and before it is written. In
 * production the missed shots, since one fired first has to be written first, and then
 * {@code DuelManager}: a hit from outside a duel ends it. Behind this so the recorder can be built in a test
 * with no duels.
 */
@FunctionalInterface
public interface JudgedHits {

    /** Tells nobody. */
    @NotNull JudgedHits NONE = (_, _, _) -> { };

    /**
     * @param answeringAttacker who answers for the hit
     * @param answeringVictim   whose side whoever was hit is on: themselves, or their owner
     * @param lawful            whether it was no crime as it landed
     */
    void judged(@NotNull UUID answeringAttacker, @NotNull UUID answeringVictim, boolean lawful);
}
