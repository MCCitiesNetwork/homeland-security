package net.democracycraft.homelandSecurity.internal.data.damage;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousProjectileAttackDto;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.UUID;

/**
 * Implementation of {@link AnonymousProjectileAttackDto} for projectiles without an attacker (e.g. from a dispenser).
 */
public class AnonymousProjectileAttackDtoImp extends AnonymousAttackDtoImp implements AnonymousProjectileAttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final byte[] weaponBytes;
    private final byte[] projectileBytes;
    private final double distanceFromTarget;
    private final double yawAtShot;
    private final double pitchAtShot;

    public AnonymousProjectileAttackDtoImp(@NotNull TimestampDto timestamp,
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
        super(timestamp, victimUniqueIdentifier, location, wasHit, damage, wasLethal);
        this.weaponBytes = weaponBytes.clone();
        this.projectileBytes = projectileBytes.clone();
        this.distanceFromTarget = distanceFromTarget;
        this.yawAtShot = yawAtShot;
        this.pitchAtShot = pitchAtShot;
    }

    @Override
    public byte[] getWeaponBytes() {
        return weaponBytes.clone();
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
