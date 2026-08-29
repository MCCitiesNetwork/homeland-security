package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.internal.data.damage.AnonymousAttackDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.DamageType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads all attack/damage rows from the {@code attacks} table.
 */
public final class AttacksModule implements InvestigationSaveModule {

    private final HomelandSecurity plugin;

    public AttacksModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(
            @NotNull MurderInvestigationDto dto,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (AttackDto attack : dto.fight().getAttacks()) {
            // First check if attack already exists to avoid duplicate key error
            CompletableFuture<Void> future = databaseBootstrap.getAttacksTableDaoRepository()
                    .findByColumnAsync("unique_identifier", attack.getUniqueIdentifier())
                    .thenCompose(existing -> {
                        if (!existing.isEmpty()) {
                            // Attack already saved, skip insert
                            return CompletableFuture.completedFuture(null);
                        }
                        AttacksTableDaoImpl entity = toEntity(dto.uniqueIdentifier(), attack);
                        return databaseBootstrap.getAttacksTableDaoRepository()
                                .saveAsync(entity)
                                .thenApply(ignored -> null);
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(
            @NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            CompletableFuture<Void> future = databaseBootstrap.getAttacksTableDaoRepository()
                    .findByInvestigationUniqueIdentifierAsync(investigationId)
                    .thenAccept(attacks -> {
                        MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                        if (builder != null) {
                            for (AttacksTableDao dao : attacks) {
                                AttackDto attackDto = fromEntity(dao);
                                builder.addAttack(attackDto);
                            }
                        }
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private AttacksTableDaoImpl toEntity(@NotNull UUID investigationUuid, @NotNull AttackDto attack) {
        AttacksTableDaoImpl.Builder builder = AttacksTableDaoImpl.builder()
                .uniqueIdentifier(attack.getUniqueIdentifier())
                .investigationUniqueIdentifier(investigationUuid)
                .damageType(DamageType.fromDto(attack).name())
                .timestampEpochMs(attack.getTimestamp().toEpochMilliUtc())
                .victimUniqueIdentifier(attack.getVictimUniqueIdentifier())
                .world(attack.getLocation().world().toString())
                .x(attack.getLocation().x())
                .y(attack.getLocation().y())
                .z(attack.getLocation().z())
                .wasHit(attack.wasHit())
                .damage(attack.getDamage())
                .wasLethal(attack.wasLethal());

        // Entity attack specific fields
        if (attack instanceof EntityAttackDto entityAttack) {
            builder.damagerEntityType(entityAttack.getEntityType());
        }

        // Attacker attack specific fields
        if (attack instanceof AttackerAttackDto attackerAttack) {
            builder.attackerUniqueIdentifier(attackerAttack.getAttackerUniqueIdentifier());
        }

        // Weapon attack specific fields
        if (attack instanceof WeaponAttackDto weaponAttack) {
            builder.weaponBytes(weaponAttack.getWeaponBytes());
        }

        // Projectile attack specific fields
        if (attack instanceof ProjectileAttackDto projectileAttack) {
            builder.projectileBytes(projectileAttack.getProjectileBytes());
            builder.distance(projectileAttack.distanceFromTarget());
            builder.yaw(projectileAttack.yawAngleAtShot());
            builder.pitch(projectileAttack.pitchAngleAtShot());
        }

        return builder.build();
    }

    private @NotNull AttackDto fromEntity(@NotNull AttacksTableDao dao) {
        DamageType damageType = DamageType.fromDb(dao.getDamageType());
        LocationDto location = LocationDto.of(
                UUID.fromString(dao.getWorld()),
                dao.getX(),
                dao.getY(),
                dao.getZ()
        );

        return switch (damageType) {
            case PROJECTILE -> ProjectileAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getAttackerUniqueIdentifier(),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getWeaponBytes() != null ? dao.getWeaponBytes() : new byte[0],
                    dao.getProjectileBytes() != null ? dao.getProjectileBytes() : new byte[0],
                    dao.getDistance() != null ? dao.getDistance() : 0.0,
                    dao.getYaw() != null ? dao.getYaw() : 0.0,
                    dao.getPitch() != null ? dao.getPitch() : 0.0
            );
            case WEAPON -> WeaponAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getAttackerUniqueIdentifier(),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getWeaponBytes() != null ? dao.getWeaponBytes() : new byte[0]
            );
            case ENTITY -> EntityAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getDamagerEntityType() != null ? dao.getDamagerEntityType() : "UNKNOWN"
            );
            case ANONYMOUS -> new AnonymousAttackDtoImp(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal()
            );
        };
    }

    @Override
    public @NotNull String getModuleName() {
        return "Attacks";
    }
}

