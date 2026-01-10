package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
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
    @NotNull Collection<FightDto> getFights();

    /**
     * @return fight by fight uuid, or null if not present.
     */
    @Nullable FightDto getFight(@NotNull UUID fightUniqueIdentifier);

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

