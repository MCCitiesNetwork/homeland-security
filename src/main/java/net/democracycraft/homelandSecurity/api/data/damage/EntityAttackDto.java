package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.EntityAttackDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Damage record where the source is an entity.
 * <p>
 * This DTO does not require an attacker UUID; it only describes the damaging entity type.
 */
public interface EntityAttackDto extends AttackDto {

    /**
     * @return the entity type responsible for the damage (e.g., Minecraft entity type key/name).
     */
    @NotNull String getEntityType();

    @Contract("_, _, _, _, _, _, _ -> new")
    static @NotNull EntityAttackDto of(
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        return new EntityAttackDtoImp(timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal, entityType);
    }

    @Contract("_,_, _, _, _, _, _, _ -> new")
    static @NotNull EntityAttackDto of(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        return new EntityAttackDtoImp(attackUniqueIdentifier, timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal, entityType);
    }


}
