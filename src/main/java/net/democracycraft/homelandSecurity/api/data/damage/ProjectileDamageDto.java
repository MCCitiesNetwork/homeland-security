package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.ProjectileDamageDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface ProjectileDamageDto extends WeaponDamageDto {

    byte[] getProjectileBytes();

    double distanceFromTarget();

    double yawAngleAtShot();

    double pitchAngleAtShot();

    @Contract("_,_,_,_,_,_,_,_,_,_,_,_ -> new")
    static @NotNull ProjectileDamageDto of(@NotNull TimestampDto timestamp,
                                           @NotNull UUID attackerUniqueIdentifier,
                                           @NotNull UUID victimUniqueIdentifier,
                                           @NotNull LocationDto location,
                                           boolean wasHit,
                                           double damage,
                                           boolean wasLethal,
                                           byte @NotNull [] weaponBytes,
                                           byte @NotNull [] projectileBytes,
                                           double distanceFromTarget,
                                           double yawAngleAtShot,
                                           double pitchAngleAtShot) {
        return new ProjectileDamageDtoImp(
                timestamp,
                attackerUniqueIdentifier,
                victimUniqueIdentifier,
                location,
                wasHit,
                damage,
                wasLethal,
                weaponBytes,
                projectileBytes,
                distanceFromTarget,
                yawAngleAtShot,
                pitchAngleAtShot
        );
    }

}
