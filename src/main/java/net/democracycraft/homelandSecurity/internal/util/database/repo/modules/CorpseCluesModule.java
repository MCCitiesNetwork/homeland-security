package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.internal.util.npc.Skins;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.PlayerCorpseClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.PlayerCorpseClueDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.TameableCorpseClueDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.TameableCorpseClueDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the corpse clue row from the appropriate table (player_corpse_clues or tameable_corpse_clues).
 */
public final class CorpseCluesModule implements InvestigationSaveModule {

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(
            @NotNull MurderInvestigationDto dto,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        if (dto.corpse() instanceof TameableCorpseDto tameable) {
            return saveTameableCorpse(dto, tameable, databaseBootstrap);
        } else if (dto.corpse() instanceof PlayerCorpseDto player) {
            return savePlayerCorpse(dto, player, databaseBootstrap);
        }

        // Unknown corpse type - complete without error
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAsync(
            @NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (UUID investigationId : builders.keySet()) {
            // Try to load player corpse first
            CompletableFuture<Void> playerFuture = databaseBootstrap.getPlayerCorpseClueDaoRepository()
                    .findByColumnAsync("investigation_uuid", investigationId)
                    .thenAccept(corpses -> {
                        if (!corpses.isEmpty()) {
                            PlayerCorpseClueDao dao = corpses.getFirst();
                            MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                            if (builder != null) {
                                PlayerCorpseDto corpseDto = fromPlayerCorpseEntity(dao);
                                builder.corpse(corpseDto);
                            }
                        }
                    });

            // Try to load tameable corpse
            CompletableFuture<Void> tameableFuture = databaseBootstrap.getTameableCorpseClueDaoRepository()
                    .findByColumnAsync("investigation_uuid", investigationId)
                    .thenAccept(corpses -> {
                        if (!corpses.isEmpty()) {
                            TameableCorpseClueDao dao = corpses.getFirst();
                            MurderInvestigationDtoBuilder builder = builders.get(investigationId);
                            if (builder != null) {
                                TameableCorpseDto corpseDto = fromTameableCorpseEntity(dao);
                                builder.corpse(corpseDto);
                            }
                        }
                    });

            futures.add(playerFuture);
            futures.add(tameableFuture);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]));
    }

    private @NotNull CompletableFuture<Void> savePlayerCorpse(
            @NotNull MurderInvestigationDto dto,
            @NotNull PlayerCorpseDto corpse,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        return databaseBootstrap.getPlayerCorpseClueDaoRepository()
                .findByColumnAsync("clue_unique_identifier", corpse.getUniqueIdentifier())
                .thenCompose(existing -> {
                    if (!existing.isEmpty()) {
                        return CompletableFuture.completedFuture(null);
                    }

                    SkinDto skin = corpse.skin();
                    PlayerCorpseClueDaoImpl entity = PlayerCorpseClueDaoImpl.builder()
                            .investigationUniqueIdentifier(dto.uniqueIdentifier())
                            .uniqueIdentifier(corpse.getUniqueIdentifier())
                            .clueType(ClueType.PLAYER_CORPSE.name())
                            .key(corpse.keyedDescribable().keyValue())
                            .namespace(corpse.keyedDescribable().keyNamespace())
                            .name(corpse.keyedDescribable().describable().namePlainText())
                            .description(corpse.keyedDescribable().describable().descriptionPlainText())
                            .worldUniqueIdentifier(corpse.location().world())
                            .x(corpse.location().x())
                            .y(corpse.location().y())
                            .z(corpse.location().z())
                            .yaw(0.0f)
                            .pitch(0.0f)
                            .ownerUniqueIdentifier(corpse.getEntityUniqueIdentifier())
                            .timeOfDeathEpochMs(corpse.getTimeOfDeath().toEpochMilliUtc())
                            .skinValue(skin == null ? null : skin.value())
                            .skinSignature(skin == null ? null : skin.signature())
                            .build();

                    return databaseBootstrap.getPlayerCorpseClueDaoRepository()
                            .saveAsync(entity)
                            .thenApply(_ -> null);
                });
    }

    /**
     * Writes a skin onto a player corpse row saved without one - a corpse from before skins were
     * kept, or a Bedrock player's whose skin arrived after the save. Saving only ever inserts, so
     * without this such a corpse would be looked up over the network on every boot.
     */
    public @NotNull CompletableFuture<Void> saveSkinAsync(
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull SkinDto skin,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {
        var repository = databaseBootstrap.getPlayerCorpseClueDaoRepository();
        return repository.loadAsync(corpseUniqueIdentifier).thenCompose(found -> {
            if (found.isEmpty()) {
                return CompletableFuture.completedFuture(null);
            }
            PlayerCorpseClueDao row = found.get();
            PlayerCorpseClueDaoImpl withSkin = PlayerCorpseClueDaoImpl.builder()
                    .investigationUniqueIdentifier(row.getInvestigationUniqueIdentifier())
                    .uniqueIdentifier(row.getUniqueIdentifier())
                    .clueType(row.getClueType())
                    .key(row.getKey())
                    .namespace(row.getNamespace())
                    .name(row.getName())
                    .description(row.getDescription())
                    .worldUniqueIdentifier(row.getWorldUniqueIdentifier())
                    .x(row.getX())
                    .y(row.getY())
                    .z(row.getZ())
                    .yaw(row.getYaw())
                    .pitch(row.getPitch())
                    .ownerUniqueIdentifier(row.getOwnerUniqueIdentifier())
                    .timeOfDeathEpochMs(row.getTimeOfDeathEpochMs())
                    .skinValue(skin.value())
                    .skinSignature(skin.signature())
                    .build();
            return repository.updateAsync(withSkin).thenApply(_ -> null);
        });
    }

    private @NotNull CompletableFuture<Void> saveTameableCorpse(
            @NotNull MurderInvestigationDto dto,
            @NotNull TameableCorpseDto corpse,
            @NotNull DatabaseBootstrap databaseBootstrap
    ) {

        return databaseBootstrap.getTameableCorpseClueDaoRepository()
                .findByColumnAsync("clue_unique_identifier", corpse.getUniqueIdentifier())
                .thenCompose(existing -> {
                    if (!existing.isEmpty()) {
                        return CompletableFuture.completedFuture(null);
                    }

                    TameableCorpseClueDaoImpl entity = TameableCorpseClueDaoImpl.builder()
                            .investigationUniqueIdentifier(dto.uniqueIdentifier())
                            .uniqueIdentifier(corpse.getUniqueIdentifier())
                            .clueType(ClueType.TAMEABLE_CORPSE.name())
                            .key(corpse.keyedDescribable().keyValue())
                            .namespace(corpse.keyedDescribable().keyNamespace())
                            .name(corpse.keyedDescribable().describable().namePlainText())
                            .description(corpse.keyedDescribable().describable().descriptionPlainText())
                            .worldUniqueIdentifier(corpse.location().world())
                            .x(corpse.location().x())
                            .y(corpse.location().y())
                            .z(corpse.location().z())
                            .yaw(0.0f)
                            .pitch(0.0f)
                            .ownerUniqueIdentifier(corpse.getEntityUniqueIdentifier())
                            .timeOfDeathEpochMs(corpse.getTimeOfDeath().toEpochMilliUtc())
                            .entityUniqueIdentifier(corpse.getEntityUniqueIdentifier())
                            .entityType(corpse.getEntityType())
                            .tameableOwnerUniqueIdentifier(corpse.getTameableOwnerUniqueIdentifier().toString())
                            .petSerializedComponentName(corpse.getPetSerializedComponentName())
                            .collarColor(corpse.getCollarColor())
                            .build();

                    return databaseBootstrap.getTameableCorpseClueDaoRepository()
                            .saveAsync(entity)
                            .thenApply(_ -> null);
                });
    }

    @Contract("_ -> new")
    private @NotNull PlayerCorpseDto fromPlayerCorpseEntity(@NotNull PlayerCorpseClueDao dao) {
        return PlayerCorpseDto.of(
                dao.getInvestigationUniqueIdentifier(),
                dao.getOwnerUniqueIdentifier(), // entityUniqueIdentifier
                dao.getUniqueIdentifier(),
                TimestampDto.of(dao.getTimeOfDeathEpochMs()),
                LocationDto.of(dao.getWorldUniqueIdentifier(), dao.getX(), dao.getY(), dao.getZ()),
                dao.getName(),
                Skins.of(dao.getSkinValue(), dao.getSkinSignature())
        );
    }

    @Contract("_ -> new")
    private @NotNull TameableCorpseDto fromTameableCorpseEntity(@NotNull TameableCorpseClueDao dao) {
        return TameableCorpseDto.of(
                dao.getInvestigationUniqueIdentifier(),
                UUID.fromString(dao.getTameableOwnerUniqueIdentifier()),
                dao.getUniqueIdentifier(),
                TimestampDto.of(dao.getTimeOfDeathEpochMs()),
                LocationDto.of(dao.getWorldUniqueIdentifier(), dao.getX(), dao.getY(), dao.getZ()),
                dao.getEntityUniqueIdentifier(),
                dao.getEntityType(),
                dao.getPetSerializedComponentName(),
                dao.getCollarColor()
        );
    }

    @Override
    public @NotNull String getModuleName() {
        return "CorpseClues";
    }
}
