package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

public abstract class RecordedAttackerAttack extends RecordedAttack implements AttackerAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID attackerUniqueIdentifier;
    private final @NotNull String entityType;

    protected RecordedAttackerAttack(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        super(UUID.randomUUID(), timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.attackerUniqueIdentifier = attackerUniqueIdentifier;
        this.entityType = entityType;
    }

    protected RecordedAttackerAttack(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            @NotNull String entityType
    ) {
        super(attackUniqueIdentifier, timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.attackerUniqueIdentifier = attackerUniqueIdentifier;
        this.entityType = entityType;
    }

    @Override
    public @NotNull UUID attackerUniqueIdentifier() {
        return attackerUniqueIdentifier;
    }

    @Override
    public @NotNull String entityType() {
        return entityType;
    }
}
