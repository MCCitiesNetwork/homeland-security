package net.democracycraft.homelandSecurity.api.gameplay.engine.management;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerDamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.UUID;

/**
 * Central registry for {@link DamageDto} instances.
 * <p>
 * Implementations are expected to support:
 * <ul>
 *     <li>Retrieving all currently registered damages.</li>
 *     <li>Efficient lookups by victim/attacker unique identifiers.</li>
 *     <li>Efficient lookups by damage type.</li>
 *     <li>Querying damages by a concrete {@link DamageDto} class, a parent class, or an interface.</li>
 *     <li>Adding and removing damage records at runtime.</li>
 * </ul>
 */
public interface DamageManager {

    /**
     * @return all damage records currently registered in the manager.
     */
    Collection<DamageDto> getDamages();

    /**
     * Returns all damages registered under the provided damage type.
     * <p>
     * The type may be a concrete {@link DamageDto} class, a superclass, or an interface implemented by
     * the damages.
     *
     * @param typeClass the type used to filter damages.
     * @param <DamageType> the damage subtype.
     * @return the damages that match (or were registered under) the provided type.
     */
    <DamageType extends DamageDto> Collection<DamageType> getDamagesByType(Class<DamageType> typeClass);

    /**
     * Returns all damages received by the given victim.
     *
     * @param victimUniqueIdentifier victim unique id.
     * @return non-null snapshot of victim damages.
     */
    @NotNull Collection<DamageDto> getDamagesByVictim(@NotNull UUID victimUniqueIdentifier);

    /**
     * Returns all damages caused by the given attacker.
     *
     * @param attackerUniqueIdentifier attacker unique id.
     * @return non-null snapshot of attacker-owned damages.
     */
    @NotNull Collection<AttackerDamageDto> getDamagesByAttacker(@NotNull UUID attackerUniqueIdentifier);

    /**
     * Returns attacker-owned damages registered under the provided damage type.
     *
     * @param attackerUniqueIdentifier attacker unique id.
     * @param typeClass damage type used to filter.
     * @param <DamageType> damage subtype.
     * @return non-null snapshot of matching damages.
     */
    @NotNull <DamageType extends DamageDto> Collection<DamageType> getDamagesByAttackerAndType(@NotNull UUID attackerUniqueIdentifier,
                                                                                              @NotNull Class<DamageType> typeClass);

    /**
     * Registers a damage record in the manager.
     *
     * @param damage the damage record to register.
     * @param <DamageType> the specific damage subtype.
     */
    <DamageType extends DamageDto> void addDamage(DamageType damage);

    /**
     * Unregisters a damage record from the manager.
     *
     * @param damage the damage record to unregister.
     */
    void removeDamage(DamageDto damage);
}
