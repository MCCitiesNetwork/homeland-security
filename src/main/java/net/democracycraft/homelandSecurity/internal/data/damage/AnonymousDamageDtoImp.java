package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousDamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base implementation for {@link AnonymousDamageDto}.
 */
public class AnonymousDamageDtoImp extends DamageDtoImp implements AnonymousDamageDto {

    public AnonymousDamageDtoImp(@NotNull TimestampDto timestamp,
                                 @NotNull UUID victimUniqueIdentifier,
                                 @NotNull LocationDto location,
                                 boolean wasHit,
                                 double damage,
                                 boolean wasLethal) {
        super(UUID.randomUUID(), timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
    }
}
