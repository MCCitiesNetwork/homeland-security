package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Central registry for {@link FightDto} instances.
 * <p>
 * Implementations should provide efficient lookups by victim/attacker unique identifiers.
 */
public interface FightManager {

    /**
     * @return all fights currently registered.
     */
    @NotNull Collection<FightDto> fights();

    /**
     * @return fight by fight uuid, or empty when there is none.
     */
    @NotNull Optional<FightDto> getFight(@NotNull UUID fightUniqueIdentifier);

    /**
     * @return fights for a given victim.
     */
    @NotNull Collection<FightDto> getFightsByVictim(@NotNull UUID victimUniqueIdentifier);

    /**
     * @return fights involving a given attacker.
     */
    @NotNull Collection<FightDto> getFightsByAttacker(@NotNull UUID attackerUniqueIdentifier);

    /**
     * Adds (or replaces) a fight in the manager.
     */
    void addFight(@NotNull FightDto fight);

    /**
     * Removes a fight from the manager.
     */
    void removeFight(@NotNull FightDto fight);
}

