package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Why a hit is lawful as it lands, or that it is a crime: whether killing the victim with it, there
 * and then, would be no crime, and why.
 * <p>
 * {@code CrimeScope} in production. Behind this so the recorder can be built in a test with no
 * worlds, regions or duels to ask.
 */
@FunctionalInterface
public interface LawfulHits {

    /** No hit is lawful: for recording where there is nothing to ask. */
    @NotNull LawfulHits NONE = (_, _, _, _) -> Lawfulness.CRIME;

    /**
     * @param victim            who was hit
     * @param answeringVictim   whose side they are on: themselves, or their owner
     * @param answeringAttacker who answers for the hit
     * @param where             where the victim is
     */
    @NotNull Lawfulness lawfulness(@NotNull UUID victim, @NotNull UUID answeringVictim, @NotNull UUID answeringAttacker, @NotNull Location where);
}
