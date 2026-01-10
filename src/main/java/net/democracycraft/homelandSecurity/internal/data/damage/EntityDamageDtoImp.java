package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.EntityDamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Immutable implementation of {@link EntityDamageDto} for generic entity-caused damage.
 */
public class EntityDamageDtoImp extends DamageDtoImp implements EntityDamageDto {

    private final @NotNull String entityType;

    public EntityDamageDtoImp(@NotNull TimestampDto timestamp,
                              @NotNull UUID victimUniqueIdentifier,
                              @NotNull LocationDto location,
                              boolean wasHit,
                              double damage,
                              boolean wasLethal,
                              @NotNull String entityType) {
        super(UUID.randomUUID(), timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.entityType = entityType;
    }

    @Override
    public @NotNull String getEntityType() {
        return entityType;
    }
}
