package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Base implementation for {@link AnonymousAttackDto}.
 */
public class AnonymousAttackDtoImp extends AttackDtoImp implements AnonymousAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    public AnonymousAttackDtoImp(
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal
    ) {
        super(UUID.randomUUID(), timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
    }

    public AnonymousAttackDtoImp(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal
    ) {
        super(attackUniqueIdentifier, timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
    }
}
