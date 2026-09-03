package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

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
                        AttacksTableDaoImpl entity = AttackRowMapper.toEntity(dto.uniqueIdentifier(), attack);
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
                                AttackDto attackDto = AttackRowMapper.fromEntity(dao);
                                builder.addAttack(attackDto);
                            }
                        }
                    });
            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    @Override
    public @NotNull String getModuleName() {
        return "Attacks";
    }
}

