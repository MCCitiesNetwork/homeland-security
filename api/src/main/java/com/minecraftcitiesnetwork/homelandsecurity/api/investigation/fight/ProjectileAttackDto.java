package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface ProjectileAttackDto extends WeaponAttackDto {

    byte @NotNull [] projectileBytes();

    double distanceFromTarget();

    double yawAngleAtShot();

    double pitchAngleAtShot();

    @Contract("_,_,_,_,_,_,_,_,_,_,_,_ -> new")
    static @NotNull ProjectileAttackDto of(
            @NotNull TimestampDto timestamp,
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
            double pitchAngleAtShot
    ) {
        return new RecordedProjectileAttack(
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

    @Contract("_,_,_,_,_,_,_,_,_,_,_,_,_ -> new")
    static @NotNull ProjectileAttackDto of(
            @NotNull UUID attackUniqueIdentifier,
            @NotNull TimestampDto timestamp,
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
            double pitchAngleAtShot
    ) {
        return new RecordedProjectileAttack(
                attackUniqueIdentifier,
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
