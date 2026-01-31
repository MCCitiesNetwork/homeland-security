package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * Central registry for {@link AttackDto} instances.
 * <p>
 * Implementations are expected to support:
 * <ul>
 *     <li>Retrieving all currently registered damages.</li>
 *     <li>Efficient lookups by victim/attacker unique identifiers.</li>
 *     <li>Efficient lookups by damage type.</li>
 *     <li>Querying damages by a concrete {@link AttackDto} class, a parent class, or an interface.</li>
 *     <li>Adding and removing damage records at runtime.</li>
 * </ul>
 */
public interface DamageManager {

    /**
     * @return all damage records currently registered in the manager.
     */
    @NotNull Collection<AttackDto> getDamages();

    /**
     * Returns all damages registered under the provided damage type.
     * <p>
     * The type may be a concrete {@link AttackDto} class, a superclass, or an interface implemented by
     * the damages.
     *
     * @param typeClass the type used to filter damages.
     * @param <DamageType> the damage subtype.
     * @return the damages that match (or were registered under) the provided type.
     */
    <DamageType extends AttackDto> @NotNull Collection<DamageType> getDamagesByType(@NotNull Class<DamageType> typeClass);

    /**
     * Returns all damages received by the given victim.
     *
     * @param victimUniqueIdentifier victim unique id.
     * @return non-null snapshot of victim damages.
     */
    @NotNull Collection<AttackDto> getDamagesByVictim(@NotNull UUID victimUniqueIdentifier);

    /**
     * Returns all damages caused by the given attacker.
     *
     * @param attackerUniqueIdentifier attacker unique id.
     * @return non-null snapshot of attacker-owned damages.
     */
    @NotNull Collection<AttackerAttackDto> getDamagesByAttacker(@NotNull UUID attackerUniqueIdentifier);

    /**
     * Returns attacker-owned damages registered under the provided damage type.
     *
     * @param attackerUniqueIdentifier attacker unique id.
     * @param typeClass damage type used to filter.
     * @param <DamageType> damage subtype.
     * @return non-null snapshot of matching damages.
     */
    @NotNull <DamageType extends AttackDto> Collection<DamageType> getDamagesByAttackerAndType(@NotNull UUID attackerUniqueIdentifier,
                                                                                               @NotNull Class<DamageType> typeClass);

    /**
     * Registers a damage record in the manager.
     *
     * @param damage the damage record to register.
     * @param <DamageType> the specific damage subtype.
     */
    <DamageType extends AttackDto> void addDamage(DamageType damage);

    /**
     * Unregisters a damage record from the manager.
     *
     * @param damage the damage record to unregister.
     */
    void removeDamage(@NotNull AttackDto damage);
}
