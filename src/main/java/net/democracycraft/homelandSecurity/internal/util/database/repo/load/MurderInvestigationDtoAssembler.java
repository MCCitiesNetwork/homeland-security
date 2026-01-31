package net.democracycraft.homelandSecurity.internal.util.database.repo.load;

import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.CorpseDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.internal.data.*;
import net.democracycraft.homelandSecurity.internal.data.damage.*;
import net.democracycraft.homelandSecurity.internal.data.investigation.MurderInvestigationDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.item.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.PlayerCorpseDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.corpse.entity.TameableCorpseDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.*;
import net.democracycraft.homelandSecurity.internal.util.database.repo.load.modules.*;
import net.democracycraft.homelandSecurity.internal.util.database.repo.DamageType;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Assembles {@link MurderInvestigationDto} instances from pre-fetched module data.
 */
public final class MurderInvestigationDtoAssembler {

    private MurderInvestigationDtoAssembler() {
    }

    public static List<MurderInvestigationDto> assemble(InvestigationLoadContext ctx) {
        List<InvestigationsTableDao> baseRows = ctx.get(BaseInvestigationsLoadModule.BASE_ROWS);
        if (baseRows == null || baseRows.isEmpty()) return List.of();

        Map<UUID, MurderInvestigationDao> murderByInv = ctx.get(MurderSubtypeLoadModule.MURDER_BY_INVESTIGATION_UUID);
        Map<UUID, FightsTableDao> fightsByInv = ctx.get(FightLoadModule.FIGHTS_BY_INVESTIGATION_UUID);
        Map<UUID, List<DamagesTableDao>> damagesByInv = ctx.get(DamagesLoadModule.DAMAGES_BY_INVESTIGATION_UUID);
        Map<UUID, List<ItemClueDao>> itemCluesByInv = ctx.get(ItemCluesLoadModule.ITEM_CLUES_BY_INVESTIGATION_UUID);
        Map<UUID, PlayerCorpseClueTableDao> playerCorpseByInv = ctx.get(CorpseCluesLoadModule.PLAYER_CORPSE_BY_INVESTIGATION_UUID);
        Map<UUID, TameableCorpseClueTableDao> tameableCorpseByInv = ctx.get(CorpseCluesLoadModule.TAMEABLE_CORPSE_BY_INVESTIGATION_UUID);

        List<MurderInvestigationDto> out = new ArrayList<>();

        for (InvestigationsTableDao baseRow : baseRows) {
            UUID invId = baseRow.getUniqueIdentifier();
            if (invId == null) continue;

            MurderInvestigationDao murderRow = murderByInv == null ? null : murderByInv.get(invId);
            if (murderRow == null) continue;

            FightsTableDao fightRow = fightsByInv == null ? null : fightsByInv.get(invId);
            if (fightRow == null) continue;

            List<DamagesTableDao> damageRows = damagesByInv == null ? List.of() : damagesByInv.getOrDefault(invId, List.of());
            FightDto fightDto = toFightDto(fightRow, damageRows);

            CorpseDto corpseDto = resolveCorpseDto(invId, playerCorpseByInv, tameableCorpseByInv);
            if (corpseDto == null) continue;

            List<ClueDto> clueDtos = new ArrayList<>();
            for (ItemClueDao itemRow : itemCluesByInv == null ? List.<ItemClueDao>of() : itemCluesByInv.getOrDefault(invId, List.of())) {
                ItemClueDto itemDto = toItemClueDto(itemRow);
                if (itemDto != null) clueDtos.add(itemDto);
            }
            clueDtos.add(corpseDto);

            out.add(new MurderInvestigationDtoImp(
                    invId,
                    baseRow.getTitlePlainText(),
                    baseRow.getStatus(),
                    TimestampDto.of(baseRow.getCreatedAtEpochMs()),
                    clueDtos,
                    corpseDto,
                    murderRow.isSelfDefence(),
                    fightDto,
                    parseDeathCause(murderRow)
            ));
        }

        return out;
    }

    private static FightDto toFightDto(FightsTableDao fightRow, List<DamagesTableDao> damageRows) {
        List<AttackDto> attackDtos = damageRows.stream()
                .sorted(Comparator.comparingLong(DamagesTableDao::getTimestampEpochMs))
                .map(MurderInvestigationDtoAssembler::toDamageDto)
                .toList();

        Set<UUID> involved = new HashSet<>();
        for (AttackDto damage : attackDtos) {
            if (damage instanceof AttackerAttackDto attackerDamage) {
                involved.add(attackerDamage.getAttackerUniqueIdentifier());
            }
            involved.add(damage.getVictimUniqueIdentifier());
        }

        return new FightDtoImp(
                TimestampDto.of(fightRow.getFightStartEpochMs()),
                TimestampDto.of(fightRow.getFightEndEpochMs()),
                attackDtos,
                involved,
                fightRow.getFightUniqueIdentifier()
        );
    }

    private static AttackDto toDamageDto(DamagesTableDao row) {
        var location = new LocationDtoImp(row.getX(), row.getY(), row.getZ(), UUID.fromString(row.getWorld()));
        var timeStamp = TimestampDto.of(row.getTimestampEpochMs());

        DamageType type = DamageType.fromDb(row.getDamageType());

        if (row.getProjectileBytes() != null) {
            byte[] weapon = row.getWeaponBytes() == null ? new byte[0] : row.getWeaponBytes();
            byte[] projectile = row.getProjectileBytes();

            double distance = row.getDistance() == null ? 0d : row.getDistance();
            double yaw = row.getYaw() == null ? 0d : row.getYaw();
            double pitch = row.getPitch() == null ? 0d : row.getPitch();

            if (row.getAttackerUniqueIdentifier() != null) {
                return new ProjectileAttackDtoImp(
                        timeStamp,
                        row.getAttackerUniqueIdentifier(),
                        row.getVictimUniqueIdentifier(),
                        location,
                        row.wasHit(),
                        row.getDamage(),
                        row.wasLethal(),
                        weapon,
                        projectile,
                        distance,
                        yaw,
                        pitch
                );
            }

            return new AnonymousProjectileAttackDtoImp(
                    timeStamp,
                    row.getVictimUniqueIdentifier(),
                    location,
                    row.wasHit(),
                    row.getDamage(),
                    row.wasLethal(),
                    weapon,
                    projectile,
                    distance,
                    yaw,
                    pitch
            );
        }

        if (row.getWeaponBytes() != null) {
            if (row.getAttackerUniqueIdentifier() != null) {
                return new WeaponAttackDtoImp(
                        timeStamp,
                        row.getAttackerUniqueIdentifier(),
                        row.getVictimUniqueIdentifier(),
                        location,
                        row.wasHit(),
                        row.getDamage(),
                        row.wasLethal(),
                        row.getWeaponBytes()
                );
            }
            return new AnonymousAttackDtoImp(timeStamp, row.getVictimUniqueIdentifier(), location, row.wasHit(), row.getDamage(), row.wasLethal());
        }

        if (type == DamageType.ENTITY && row.getDamagerEntityType() != null) {
            return new EntityAttackDtoImp(timeStamp, row.getVictimUniqueIdentifier(), location, row.wasHit(), row.getDamage(), row.wasLethal(), row.getDamagerEntityType());
        }

        return new AnonymousAttackDtoImp(timeStamp, row.getVictimUniqueIdentifier(), location, row.wasHit(), row.getDamage(), row.wasLethal());
    }

    private static ItemClueDto toItemClueDto(ItemClueDao row) {
        var describable = new DescribableDtoImp(row.getName() == null ? "" : row.getName(), row.getDescription() == null ? "" : row.getDescription());
        var kd = new KeyedDescribableDtoImp(row.getNamespace() == null ? "" : row.getNamespace(), row.getKey() == null ? "" : row.getKey(), describable);

        UUID worldUuid = row.getWorldUniqueIdentifier();
        if (worldUuid == null) {
            return null;
        }

        var loc = new LocationDtoImp(
                row.getX() == null ? 0d : row.getX(),
                row.getY() == null ? 0d : row.getY(),
                row.getZ() == null ? 0d : row.getZ(),
                worldUuid
        );

        UUID owner = row.getOwnerUniqueIdentifier() == null ? row.getInvestigationUniqueIdentifier() : row.getOwnerUniqueIdentifier();
        return new ItemClueDtoImp(
                row.getUniqueIdentifier(),
                owner,
                kd,
                loc,
                row.getItemBytes(),
                row.getInvestigationUniqueIdentifier()
        );
    }

    private static @Nullable CorpseDto resolveCorpseDto(UUID investigationUuid,
                                                        Map<UUID, PlayerCorpseClueTableDao> playerByInv,
                                                        Map<UUID, TameableCorpseClueTableDao> tameableByInv) {
        PlayerCorpseClueTableDao player = playerByInv == null ? null : playerByInv.get(investigationUuid);
        if (player != null) {
            UUID worldUuid = player.getWorldUniqueIdentifier();
            if (worldUuid == null) return null;
            return new PlayerCorpseDtoImp(
                    player.getInvestigationUniqueIdentifier(),
                    player.getUniqueIdentifier(),
                    TimestampDto.of(player.getTimeOfDeathEpochMs()),
                    new LocationDtoImp(
                            player.getX() == null ? 0d : player.getX(),
                            player.getY() == null ? 0d : player.getY(),
                            player.getZ() == null ? 0d : player.getZ(),
                            worldUuid
                    ),
                    player.getOwnerUniqueIdentifier()
            );
        }

        TameableCorpseClueTableDao tameable = tameableByInv == null ? null : tameableByInv.get(investigationUuid);
        if (tameable != null) {
            UUID worldUuid = tameable.getWorldUniqueIdentifier();
            if (worldUuid == null) return null;
            return new TameableCorpseDtoImp(
                    tameable.getInvestigationUniqueIdentifier(),
                    UUID.fromString(tameable.getTameableOwnerUuid()),
                    tameable.getUniqueIdentifier(),
                    TimestampDto.of(tameable.getTimeOfDeathEpochMs()),
                    new LocationDtoImp(
                            tameable.getX() == null ? 0d : tameable.getX(),
                            tameable.getY() == null ? 0d : tameable.getY(),
                            tameable.getZ() == null ? 0d : tameable.getZ(),
                            worldUuid
                    ),
                    tameable.getEntityUniqueIdentifier(),
                    tameable.getEntityType(),
                    tameable.getPetSerializedComponentName(),
                    tameable.getCollarColor()
            );
        }

        return null;
    }

    private static DeathCause parseDeathCause(MurderInvestigationDao murderRow) {
        try {
            String raw = murderRow.getDeathCause();
            if (raw == null || raw.isBlank()) return DeathCause.UNKNOWN;
            return DeathCause.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (Throwable t) {
            return DeathCause.UNKNOWN;
        }
    }

}
