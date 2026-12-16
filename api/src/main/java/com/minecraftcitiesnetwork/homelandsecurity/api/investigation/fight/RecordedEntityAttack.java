package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Immutable implementation of {@link EntityAttackDto} for generic entity-caused damage.
 */
public class RecordedEntityAttack extends RecordedAttack implements EntityAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull String entityType;

    public RecordedEntityAttack(
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        super(UUID.randomUUID(), timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.entityType = entityType;
    }

    public RecordedEntityAttack(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        super(attackUniqueIdentifier, timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.entityType = entityType;
    }

    @Override
    public @NotNull String entityType() {
        return entityType;
    }
}
