package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.AnonymousAttackDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A {@link AttackDto} whose source/owner is unknown or not applicable.
 * <p>
 * Examples: fall damage, environmental damage (lava/fire), dispenser shots, etc.
 */
public interface AnonymousAttackDto extends AttackDto {
    @Contract("_, _, _, _, _, _ -> new")
    static @NotNull AnonymousAttackDto of(@NotNull TimestampDto timestamp,
                                          @NotNull UUID victimUniqueIdentifier,
                                          @NotNull LocationDto location,
                                          boolean wasHit,
                                          double damage,
                                          boolean wasLethal) {
        return new AnonymousAttackDtoImp(timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
    }
}
