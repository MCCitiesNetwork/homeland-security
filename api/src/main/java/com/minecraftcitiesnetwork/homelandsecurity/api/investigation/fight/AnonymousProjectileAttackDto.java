package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Projectile damage where the shooter/attacker is unknown or not applicable.
 * <p>
 * This is typically caused by dispensers or other non-entity sources.
 */
public interface AnonymousProjectileAttackDto extends AnonymousAttackDto {

    byte @NotNull [] weaponBytes();

    byte @NotNull [] projectileBytes();

    double distanceFromTarget();

    double yawAngleAtShot();

    double pitchAngleAtShot();

    @Contract("_,_,_,_,_,_,_,_,_,_,_ -> new")
    static @NotNull AnonymousProjectileAttackDto of(@NotNull TimestampDto timestamp,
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
        return new RecordedAnonymousProjectileAttack(
                timestamp,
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
