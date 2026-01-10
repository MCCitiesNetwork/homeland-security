package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponDamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Immutable implementation of {@link WeaponDamageDto} for melee/weapon hits.
 */
public class WeaponDamageDtoImp extends AttackerDamageDtoImp implements WeaponDamageDto {

    private final byte[] weaponBytes;

    public WeaponDamageDtoImp(@NotNull TimestampDto timestamp,
                              @NotNull UUID attackerUniqueIdentifier,
                              @NotNull UUID victimUniqueIdentifier,
                              @NotNull LocationDto location,
                              boolean wasHit,
                              double damage,
                              boolean wasLethal,
                              byte @NotNull [] weaponBytes) {
        super(timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                "UNKNOWN"
        );
        this.weaponBytes = weaponBytes.clone();
    }

    @Override
    public byte[] getWeaponBytes() {
        return weaponBytes.clone();
    }
}
