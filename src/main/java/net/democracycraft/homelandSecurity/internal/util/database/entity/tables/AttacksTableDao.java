package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.democracyLib.api.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDao;

import java.util.UUID;

/**
 * Base table for all damage events tied to an investigation.
 * <p>
 * Every damage row is linked to an investigation via FK. A fight is inferred by investigation UUID.
 */
@Table("attacks")
public interface AttacksTableDao {

    @Column(name = "unique_identifier", nullable = false, type = SqlType.VARCHAR, length = 36)
    @PrimaryKey
    UUID getUniqueIdentifier();

    @Column(name = "investigation_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @ForeignKey(
            referencesDao = InvestigationDao.class,
            referencesColumn = "investigation_unique_identifier",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "damage_type", nullable = false, type = SqlType.VARCHAR, length = 64)
    @Index
    String getDamageType();

    @Column(name = "timestamp_epoch_ms", nullable = false, type = SqlType.BIGINT)
    long getTimestampEpochMs();

    @Column(name = "victim_uuid", nullable = false, type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getVictimUniqueIdentifier();

    @Column(name = "world", nullable = false, type = SqlType.VARCHAR, length = 64)
    String getWorld();

    @Column(name = "attack_x_location", nullable = false, type = SqlType.DOUBLE)
    double getX();

    @Column(name = "attack_y_location", nullable = false, type = SqlType.DOUBLE)
    double getY();

    @Column(name = "attack_<_location", nullable = false, type = SqlType.DOUBLE)
    double getZ();

    @Column(name = "was_hit", nullable = false, type = SqlType.BOOLEAN)
    boolean wasHit();

    @Column(name = "damage", nullable = false, type = SqlType.DOUBLE)
    double getDamage();

    @Column(name = "was_lethal", nullable = false, type = SqlType.BOOLEAN)
    boolean wasLethal();

    // Attacker-related (nullable)
    @Column(name = "attacker_uuid", type = SqlType.VARCHAR, length = 36)
    @Index
    UUID getAttackerUniqueIdentifier();

    // EntityDamageDto only
    @Column(name = "damager_entity_type", type = SqlType.VARCHAR, length = 64)
    String getDamagerEntityType();

    // WeaponDamageDto / ProjectileDamageDto
    @Column(name = "weapon_bytes", type = SqlType.BLOB)
    byte[] getWeaponBytes();

    // ProjectileDamageDto
    @Column(name = "projectile_bytes", type = SqlType.BLOB)
    byte[] getProjectileBytes();

    @Column(name = "distance", type = SqlType.DOUBLE)
    Double getDistance();

    @Column(name = "yaw", type = SqlType.DOUBLE)
    Double getYaw();

    @Column(name = "pitch", type = SqlType.DOUBLE)
    Double getPitch();
}
