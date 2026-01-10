package net.democracycraft.homelandSecurity.internal.util.database.repo.load.repo;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.crud.DamagesTableDaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.implementation.DamagesTableDaoImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.DamageType;

import java.sql.Connection;
import java.util.UUID;

/** Persistence operations for {@code damages}. */
public final class DamageRepository {

    private final DamagesTableDaoCrud dao;

    public DamageRepository(DamagesTableDaoCrud dao) {
        this.dao = dao;
    }

    /** @deprecated prefer {@link #DamageRepository(DamagesTableDaoCrud)} (use centralized CRUD singletons). */
    @Deprecated
    public DamageRepository(MySQLManager mysql) {
        this(new DamagesTableDaoCrud(mysql));
    }

    public void insert(Connection conn, UUID investigationUuid, DamageDto dto) {
        dao.upsert(conn, toDao(investigationUuid, dto));
    }

    private static DamagesTableDaoImp toDao(UUID investigationUuid, DamageDto dto) {
        LocationDto loc = dto.getLocation();

        String type = DamageType.fromDto(dto).name();
        UUID attackerUuid = (dto instanceof AttackerDamageDto attackerDamageDto) ? attackerDamageDto.getAttackerUniqueIdentifier() : null;
        String damagerEntityType = (dto instanceof EntityDamageDto entityDamageDto) ? entityDamageDto.getEntityType() : null;

        byte[] weaponBytes = (dto instanceof WeaponDamageDto weaponDamageDto) ? weaponDamageDto.getWeaponBytes() : null;
        byte[] projectileBytes = (dto instanceof ProjectileDamageDto projectileDamageDto) ? projectileDamageDto.getProjectileBytes() : null;

        Double distance = (dto instanceof ProjectileDamageDto projectileDamageDto) ? projectileDamageDto.distanceFromTarget() : null;
        Double yaw = (dto instanceof ProjectileDamageDto projectileDamageDto) ? projectileDamageDto.yawAngleAtShot() : null;
        Double pitch = (dto instanceof ProjectileDamageDto projectileDamageDto) ? projectileDamageDto.pitchAngleAtShot() : null;

        return new DamagesTableDaoImp(
                dto.getUniqueIdentifier(),
                investigationUuid,
                type,
                dto.getTimestamp().toEpochMilliUtc(),
                dto.getVictimUniqueIdentifier(),
                loc.world().toString(),
                loc.x(),
                loc.y(),
                loc.z(),
                dto.wasHit(),
                dto.getDamage(),
                dto.wasLethal(),
                attackerUuid,
                damagerEntityType,
                weaponBytes,
                projectileBytes,
                distance,
                yaw,
                pitch
        );
    }

}
