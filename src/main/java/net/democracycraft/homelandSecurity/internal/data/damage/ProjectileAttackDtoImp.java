package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Immutable implementation of {@link ProjectileAttackDto} for projectile hits (e.g., arrows).
 */
public class ProjectileAttackDtoImp extends WeaponAttackDtoImp implements ProjectileAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte[] projectileBytes;
    private final double distanceFromTarget;
    private final double yawAtShot;
    private final double pitchAtShot;

    public ProjectileAttackDtoImp(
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
            double yawAtShot,
            double pitchAtShot
    ) {
        super(timestamp, attackerUniqueIdentifier, victimUniqueIdentifier, location, wasHit, damage, wasLethal, weaponBytes);
        this.projectileBytes = projectileBytes.clone();
        this.distanceFromTarget = distanceFromTarget;
        this.yawAtShot = yawAtShot;
        this.pitchAtShot = pitchAtShot;
    }

    public ProjectileAttackDtoImp(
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
            double yawAtShot,
            double pitchAtShot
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
                weaponBytes
        );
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
