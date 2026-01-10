package net.democracycraft.homelandSecurity.internal.util.database.entity.tables;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationKeyDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.DamagesTableDaoImp;

import java.util.UUID;

/**
 * Base table for all damage events tied to an investigation.
 * <p>
 * Every damage row is linked to an investigation via FK. A fight is inferred by investigation UUID.
 */
@Table(value = "damages", implementation = DamagesTableDaoImp.class)
public interface DamagesTableDao extends Dao, InvestigationKeyDao {

    @PrimaryKey
    @Column(name = "uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    UUID getUniqueIdentifier();

    @Override
    @Column(name = "investigation_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @ForeignKey(
            referencesDao = InvestigationsTableDao.class,
            referencesColumn = "uuid",
            onDelete = OnDelete.CASCADE,
            onUpdate = OnUpdate.CASCADE
    )
    @Index
    UUID getInvestigationUniqueIdentifier();

    @Column(name = "damage_type", type = SqlType.VARCHAR, length = 64, nullable = false)
    @Index
    String getDamageType();

    @Column(name = "timestamp_epoch_ms", type = SqlType.BIGINT, nullable = false)
    long getTimestampEpochMs();

    @Column(name = "victim_uuid", type = SqlType.VARCHAR, length = 36, nullable = false)
    @Index
    UUID getVictimUniqueIdentifier();

    @Column(name = "world", type = SqlType.VARCHAR, length = 64, nullable = false)
    String getWorld();

    @Column(name = "x", type = SqlType.DOUBLE, nullable = false)
    double getX();

    @Column(name = "y", type = SqlType.DOUBLE, nullable = false)
    double getY();

    @Column(name = "z", type = SqlType.DOUBLE, nullable = false)
    double getZ();

    @Column(name = "was_hit", type = SqlType.BOOLEAN, nullable = false)
    boolean wasHit();

    @Column(name = "damage", type = SqlType.DOUBLE, nullable = false)
    double getDamage();

    @Column(name = "was_lethal", type = SqlType.BOOLEAN, nullable = false)
    boolean wasLethal();

    // Attacker-related (nullable)
    @Column(name = "attacker_uuid", type = SqlType.VARCHAR, length = 36, nullable = true)
    @Index
    UUID getAttackerUniqueIdentifier();

    // EntityDamageDto only
    @Column(name = "damager_entity_type", type = SqlType.VARCHAR, length = 64, nullable = true)
    String getDamagerEntityType();

    // WeaponDamageDto / ProjectileDamageDto
    @Column(name = "weapon_bytes", type = SqlType.LONGBLOB, nullable = true)
    byte[] getWeaponBytes();

    // ProjectileDamageDto
    @Column(name = "projectile_bytes", type = SqlType.LONGBLOB, nullable = true)
    byte[] getProjectileBytes();

    @Column(name = "distance", type = SqlType.DOUBLE, nullable = true)
    Double getDistance();

    @Column(name = "yaw", type = SqlType.DOUBLE, nullable = true)
    Double getYaw();

    @Column(name = "pitch", type = SqlType.DOUBLE, nullable = true)
    Double getPitch();
}
