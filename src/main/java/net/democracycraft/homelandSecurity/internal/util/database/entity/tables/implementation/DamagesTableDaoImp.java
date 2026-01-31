package net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.PersistenceConstructor;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.DamagesTableDao;

import java.util.Objects;
import java.util.UUID;

/** Simple immutable implementation of {@link DamagesTableDao}. */
public final class DamagesTableDaoImp implements DamagesTableDao {

    private final UUID uuid;
    private final UUID investigationUuid;
    private final String damageType;
    private final long timestampEpochMs;
    private final UUID victimUuid;

    private final String world;
    private final double x;
    private final double y;
    private final double z;

    private final boolean wasHit;
    private final double damage;
    private final boolean wasLethal;

    private final UUID attackerUuid;
    private final String damagerEntityType;

    private final byte[] weaponBytes;
    private final byte[] projectileBytes;
    private final Double distance;
    private final Double yaw;
    private final Double pitch;

    @PersistenceConstructor({
            "uuid",
            "investigation_uuid",
            "damage_type",
            "timestamp_epoch_ms",
            "victim_uuid",
            "world", // Need to verify if 'world' is correct column name or 'world_name' etc. Assuming 'world'.
            "x",
            "y",
            "z",
            "was_hit",
            "damage",
            "was_lethal",
            "attacker_uuid",
            "damager_entity_type",
            "weapon_bytes",
            "projectile_bytes",
            "distance",
            "yaw",
            "pitch"
    })
    public DamagesTableDaoImp(UUID uuid,
                             UUID investigationUuid,
                             String damageType,
                             long timestampEpochMs,
                             UUID victimUuid,
                             String world,
                             double x,
                             double y,
                             double z,
                             boolean wasHit,
                             double damage,
                             boolean wasLethal,
                             UUID attackerUuid,
                             String damagerEntityType,
                             byte[] weaponBytes,
                             byte[] projectileBytes,
                             Double distance,
                             Double yaw,
                             Double pitch) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.investigationUuid = Objects.requireNonNull(investigationUuid, "investigationUuid");
        this.damageType = Objects.requireNonNull(damageType, "damageType");
        this.timestampEpochMs = timestampEpochMs;
        this.victimUuid = Objects.requireNonNull(victimUuid, "victimUuid");
        this.world = Objects.requireNonNull(world, "world");
        this.x = x;
        this.y = y;
        this.z = z;
        this.wasHit = wasHit;
        this.damage = damage;
        this.wasLethal = wasLethal;
        this.attackerUuid = attackerUuid;
        this.damagerEntityType = damagerEntityType;
        this.weaponBytes = weaponBytes;
        this.projectileBytes = projectileBytes;
        this.distance = distance;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    @Override
    public UUID getUniqueIdentifier() {
        return uuid;
    }

    @Override
    public UUID getInvestigationUniqueIdentifier() {
        return investigationUuid;
    }

    @Override
    public String getDamageType() {
        return damageType;
    }

    @Override
    public long getTimestampEpochMs() {
        return timestampEpochMs;
    }

    @Override
    public UUID getVictimUniqueIdentifier() {
        return victimUuid;
    }

    @Override
    public String getWorld() {
        return world;
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    public double getZ() {
        return z;
    }

    @Override
    public boolean wasHit() {
        return wasHit;
    }

    @Override
    public double getDamage() {
        return damage;
    }

    @Override
    public boolean wasLethal() {
        return wasLethal;
    }

    @Override
    public UUID getAttackerUniqueIdentifier() {
        return attackerUuid;
    }

    @Override
    public String getDamagerEntityType() {
        return damagerEntityType;
    }

    @Override
    public byte[] getWeaponBytes() {
        return weaponBytes;
    }

    @Override
    public byte[] getProjectileBytes() {
        return projectileBytes;
    }

    @Override
    public Double getDistance() {
        return distance;
    }

    @Override
    public Double getYaw() {
        return yaw;
    }

    @Override
    public Double getPitch() {
        return pitch;
    }
}
