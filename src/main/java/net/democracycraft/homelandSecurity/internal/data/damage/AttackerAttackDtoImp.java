package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

public abstract class AttackerAttackDtoImp extends AttackDtoImp implements AttackerAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID attackerUniqueIdentifier;
    private final @NotNull String entityType;

    protected AttackerAttackDtoImp(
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

    protected AttackerAttackDtoImp(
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
    public @NotNull UUID getAttackerUniqueIdentifier() {
        return attackerUniqueIdentifier;
    }

    @Override
    public @NotNull String getEntityType() {
        return entityType;
    }
}
