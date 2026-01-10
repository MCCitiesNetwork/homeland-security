package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.WeaponDamageDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface WeaponDamageDto extends AttackerDamageDto {

    byte[] getWeaponBytes();

    @Contract("_, _, _, _, _, _, _, _ -> new")
    static @NotNull WeaponDamageDto of(@NotNull TimestampDto timestamp,
                                       @NotNull UUID attackerUniqueIdentifier,
                                       @NotNull UUID victimUniqueIdentifier,
                                       @NotNull LocationDto location,
                                       boolean wasHit,
                                       double damage,
                                       boolean wasLethal,
                                       byte @NotNull [] weaponBytes) {
        return new WeaponDamageDtoImp(timestamp, attackerUniqueIdentifier, victimUniqueIdentifier, location, wasHit, damage, wasLethal, weaponBytes);
    }

}
