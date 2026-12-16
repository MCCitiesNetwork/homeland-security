package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.FirstPerCase;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the corpse clue row from the appropriate table (PlayerCorpseClue or TameableCorpseClue).
 */
public final class CorpseCluesModule implements InvestigationSaveModule {

    private final @NotNull HomelandDatabase database;

    public CorpseCluesModule(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    /**
     * Written once; a corpse already stored is left as it is. A skin found later is written by
     * {@link #saveSkinsAsync}, not here.
     */
    @Override
    public void save(@NotNull SqlSession session, @NotNull MurderInvestigationDto dto, @NotNull StoredCaseRows stored) {
        if (stored.hasCorpse()) {
            return;
        }
        if (dto.corpse() instanceof TameableCorpseDto tameable) {
            session.getMapper(CorpseClueMapper.class).insertTameableIfAbsent(toTameableRow(dto.uniqueIdentifier(), tameable));
        } else if (dto.corpse() instanceof PlayerCorpseDto player) {
            session.getMapper(CorpseClueMapper.class).insertPlayerIfAbsent(toPlayerRow(dto.uniqueIdentifier(), player));
        }
        // An unknown corpse type has no table, so there is nothing more to write for it.
        stored.corpseWritten();
    }

    /**
     * One query per corpse table for every case in scope, both sent together, handed to each case's
     * builder. A case has one corpse; should a table hold two, the first in clue order is taken.
     */
    @Override
    public @NotNull CompletableFuture<Loaded> loadAsync(@NotNull CaseScope scope) {
        CompletableFuture<List<PlayerCorpseClueEntity>> players = database
                .query(CorpseClueMapper.class, mapper -> mapper.selectPlayerCorpsesIn(scope));
        CompletableFuture<List<TameableCorpseClueEntity>> pets = database
                .query(CorpseClueMapper.class, mapper -> mapper.selectTameableCorpsesIn(scope));

        return players.thenCombine(pets, this::loaded);
    }

    @NotNull Loaded loaded(@NotNull List<PlayerCorpseClueEntity> playerRows,
                                   @NotNull List<TameableCorpseClueEntity> petRows) {
        return builders -> {
            // A row naming no player is no corpse, so it is left out before the first row is picked:
            // kept, it could hide a good row of the same case. A case with only such rows still has none.
            List<PlayerCorpseClueEntity> owned = playerRows.stream()
                    .filter(row -> row.ownerEntityUniqueIdentifier() != null)
                    .toList();
            FirstPerCase.of(owned, PlayerCorpseClueEntity::investigationUuid).forEach((investigation, row) -> {
                MurderInvestigationDtoBuilder builder = builders.get(investigation);
                if (builder != null) {
                    fromPlayerCorpseEntity(row).ifPresent(builder::corpse);
                }
            });
            FirstPerCase.of(petRows, TameableCorpseClueEntity::investigationUuid).forEach((investigation, row) -> {
                MurderInvestigationDtoBuilder builder = builders.get(investigation);
                if (builder != null) {
                    builder.corpse(fromTameableCorpseEntity(row));
                }
            });
        };
    }

    /**
     * Writes a skin onto a player corpse row saved without one - a corpse from before skins were
     * kept, or a Bedrock player's whose skin arrived after the save. Saving only ever inserts, so
     * without this such a corpse would be looked up over the network on every boot.
     */
    public @NotNull CompletableFuture<Void> saveSkinAsync(
            @NotNull UUID corpseUniqueIdentifier,
            @NotNull ProfileProperty skin) {
        return saveSkinsAsync(Map.of(corpseUniqueIdentifier, skin));
    }

    /** {@link #saveSkinAsync} for many corpses at once, as one batch: the boot finds them all together. */
    public @NotNull CompletableFuture<Void> saveSkinsAsync(
            @NotNull Map<UUID, ProfileProperty> skinsByCorpse) {
        if (skinsByCorpse.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        Map<UUID, ProfileProperty> skins = Map.copyOf(skinsByCorpse);
        return database.batch(CorpseClueMapper.class, mapper ->
                skins.forEach((corpse, skin) -> mapper.updatePlayerSkin(corpse, skin.getValue(), skin.getSignature())));
    }

    private static @NotNull PlayerCorpseClueEntity toPlayerRow(@NotNull UUID investigationId, @NotNull PlayerCorpseDto corpse) {
        Optional<ProfileProperty> skin = corpse.skin();
        return PlayerCorpseClueEntity.of(
                ClueColumns.of(investigationId, corpse, ClueType.PLAYER_CORPSE.name()),
                corpse.entityUniqueIdentifier(),
                corpse.timeOfDeath().toEpochMilliUtc(),
                skin.map(ProfileProperty::getValue).orElse(null),
                skin.map(ProfileProperty::getSignature).orElse(null));
    }

    private static @NotNull TameableCorpseClueEntity toTameableRow(@NotNull UUID investigationId, @NotNull TameableCorpseDto corpse) {
        return TameableCorpseClueEntity.of(
                ClueColumns.of(investigationId, corpse, ClueType.TAMEABLE_CORPSE.name()),
                corpse.entityUniqueIdentifier(),
                corpse.timeOfDeath().toEpochMilliUtc(),
                corpse.entityUniqueIdentifier(),
                corpse.entityType(),
                corpse.tameableOwnerUniqueIdentifier(),
                corpse.petSerializedComponentName(),
                corpse.collarColor());
    }

    /** The corpse a row holds, empty for a row that names no player: the column allows it, and nothing writes it. */
    private @NotNull Optional<PlayerCorpseDto> fromPlayerCorpseEntity(@NotNull PlayerCorpseClueEntity row) {
        UUID owner = row.ownerEntityUniqueIdentifier();
        if (owner == null) {
            return Optional.empty();
        }
        ClueColumns clue = row.clue();
        return Optional.of(row.skin()
                .map(skin -> PlayerCorpseDto.of(
                        clue.investigationUuid(),
                        owner, // entityUniqueIdentifier
                        clue.clueUniqueIdentifier(),
                        TimestampDto.of(row.timeOfDeathEpochMs()),
                        clue.location(),
                        clue.name(),
                        skin))
                .orElseGet(() -> PlayerCorpseDto.of(
                        clue.investigationUuid(),
                        owner, // entityUniqueIdentifier
                        clue.clueUniqueIdentifier(),
                        TimestampDto.of(row.timeOfDeathEpochMs()),
                        clue.location(),
                        clue.name())));
    }

    @Contract("_ -> new")
    private @NotNull TameableCorpseDto fromTameableCorpseEntity(@NotNull TameableCorpseClueEntity row) {
        ClueColumns clue = row.clue();
        return TameableCorpseDto.of(
                clue.investigationUuid(),
                row.tameableOwnerUuid(),
                clue.clueUniqueIdentifier(),
                TimestampDto.of(row.timeOfDeathEpochMs()),
                clue.location(),
                row.entityUuid(),
                row.entityType(),
                row.petSerializedComponentName(),
                row.collarColor()
        );
    }

    @Override
    public @NotNull String moduleName() {
        return "CorpseClues";
    }
}
