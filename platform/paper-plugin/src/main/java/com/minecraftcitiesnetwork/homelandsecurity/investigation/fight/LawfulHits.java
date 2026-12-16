package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Whether a hit is lawful as it lands: killing the victim with it, there and then, would be no crime.
 * <p>
 * {@code CrimeScope} in production. Behind this so the recorder can be built in a test with no
 * worlds, regions or duels to ask.
 */
@FunctionalInterface
public interface LawfulHits {

    /** No hit is lawful: for recording where there is nothing to ask. */
    @NotNull LawfulHits NONE = (_, _, _, _) -> false;

    /**
     * @param victim            who was hit
     * @param answeringVictim   whose side they are on: themselves, or their owner
     * @param answeringAttacker who answers for the hit
     * @param where             where the victim is
     */
    boolean lawful(@NotNull UUID victim, @NotNull UUID answeringVictim, @NotNull UUID answeringAttacker, @NotNull Location where);
}
