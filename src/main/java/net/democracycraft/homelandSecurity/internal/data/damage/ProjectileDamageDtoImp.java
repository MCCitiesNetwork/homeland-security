package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileDamageDto;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Immutable implementation of {@link ProjectileDamageDto} for projectile hits (e.g., arrows).
 */
public class ProjectileDamageDtoImp extends WeaponDamageDtoImp implements ProjectileDamageDto {

    private final byte[] projectileBytes;
    private final double distanceFromTarget;
    private final double yawAtShot;
    private final double pitchAtShot;

    public ProjectileDamageDtoImp(@NotNull TimestampDto timestamp,
                                  @NotNull UUID attackerUniqueIdentifier,
                                  @NotNull UUID victimUniqueIdentifier,
                                  @NotNull LocationDto location,
                                  boolean wasHit,
                                  double damage,
                                  boolean wasLethal,
                                  byte @NotNull [] weaponBytes,
                                  byte @NotNull [] projectileBytes,
                                  double distanceFromTarget,
                                  double yawAtShot,
                                  double pitchAtShot) {
        super(timestamp, attackerUniqueIdentifier, victimUniqueIdentifier, location, wasHit, damage, wasLethal, weaponBytes);
        this.projectileBytes = projectileBytes.clone();
        this.distanceFromTarget = distanceFromTarget;
        this.yawAtShot = yawAtShot;
        this.pitchAtShot = pitchAtShot;
    }


    @Override
    public byte[] getProjectileBytes() {
        return projectileBytes.clone();
    }

    @Override
    public double distanceFromTarget() {
        return distanceFromTarget;
    }

    @Override
    public double yawAngleAtShot() {
        return yawAtShot;
    }

    @Override
    public double pitchAngleAtShot() {
        return pitchAtShot;
    }
}
