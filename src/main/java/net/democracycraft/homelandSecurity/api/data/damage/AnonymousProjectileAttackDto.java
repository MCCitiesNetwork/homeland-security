package net.democracycraft.homelandSecurity.api.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.internal.data.damage.AnonymousProjectileAttackDtoImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Projectile damage where the shooter/attacker is unknown or not applicable.
 * <p>
 * This is typically caused by dispensers or other non-entity sources.
 */
public interface AnonymousProjectileAttackDto extends AnonymousAttackDto {

    byte[] getWeaponBytes();

    byte[] getProjectileBytes();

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
        return new AnonymousProjectileAttackDtoImp(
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
