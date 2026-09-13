package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Immutable implementation of {@link WeaponAttackDto} for melee/weapon hits.
 */
public class WeaponAttackDtoImp extends AttackerAttackDtoImp implements WeaponAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte[] weaponBytes;

    public WeaponAttackDtoImp(
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        super(
                timestamp,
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

    public WeaponAttackDtoImp(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID attackerUniqueIdentifier,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal,
            byte @NotNull [] weaponBytes
    ) {
        super(
                attackUniqueIdentifier,
                timestamp,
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
    public byte @NotNull [] getWeaponBytes() {
        return weaponBytes.clone();
    }
}
