package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.WeaponAttackDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface WeaponAttackDto extends AttackerAttackDto {

    byte[] getWeaponBytes();

    @Contract("_, _, _, _, _, _, _, _ -> new")
    static @NotNull WeaponAttackDto of(@NotNull TimestampDto timestamp,
                                       @NotNull UUID attackerUniqueIdentifier,
                                       @NotNull UUID victimUniqueIdentifier,
                                       @NotNull LocationDto location,
                                       boolean wasHit,
                                       double damage,
                                       boolean wasLethal,
                                       byte @NotNull [] weaponBytes) {
        return new WeaponAttackDtoImp(timestamp, attackerUniqueIdentifier, victimUniqueIdentifier, location, wasHit, damage, wasLethal, weaponBytes);
    }

}
