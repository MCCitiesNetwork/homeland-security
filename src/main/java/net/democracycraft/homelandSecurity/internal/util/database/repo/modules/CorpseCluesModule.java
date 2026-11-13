package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.internal.util.npc.Skins;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.internal.util.database.FirstPerCase;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ClueColumns;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CorpseClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerCorpseClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.TameableCorpseClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.ClueType;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.StoredCaseRows;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Saves and loads the corpse clue row from the appropriate table (player_corpse_clues or tameable_corpse_clues).
 */
public final class CorpseCluesModule implements InvestigationSaveModule {

    private final HomelandDatabase database;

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
        CompletableFuture<List<PlayerCorpseClueRow>> players = database
                .query(CorpseClueMapper.class, mapper -> mapper.selectPlayerCorpsesIn(scope));
        CompletableFuture<List<TameableCorpseClueRow>> pets = database
                .query(CorpseClueMapper.class, mapper -> mapper.selectTameableCorpsesIn(scope));

        return players.thenCombine(pets, this::loaded);
    }

    private @NotNull Loaded loaded(@NotNull List<PlayerCorpseClueRow> playerRows,
                                   @NotNull List<TameableCorpseClueRow> petRows) {
        return builders -> {
            FirstPerCase.of(playerRows, PlayerCorpseClueRow::investigationUuid).forEach((investigation, row) -> {
                MurderInvestigationDtoBuilder builder = builders.get(investigation);
                if (builder != null) {
                    builder.corpse(fromPlayerCorpseEntity(row));
                }
            });
            FirstPerCase.of(petRows, TameableCorpseClueRow::investigationUuid).forEach((investigation, row) -> {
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

    private static @NotNull PlayerCorpseClueRow toPlayerRow(@NotNull UUID investigationId, @NotNull PlayerCorpseDto corpse) {
        ProfileProperty skin = corpse.skin();
        return PlayerCorpseClueRow.of(
                ClueColumns.of(investigationId, corpse, ClueType.PLAYER_CORPSE.name()),
                corpse.getEntityUniqueIdentifier(),
                corpse.getTimeOfDeath().toEpochMilliUtc(),
                skin == null ? null : skin.getValue(),
                skin == null ? null : skin.getSignature());
    }

    private static @NotNull TameableCorpseClueRow toTameableRow(@NotNull UUID investigationId, @NotNull TameableCorpseDto corpse) {
        return TameableCorpseClueRow.of(
                ClueColumns.of(investigationId, corpse, ClueType.TAMEABLE_CORPSE.name()),
                corpse.getEntityUniqueIdentifier(),
                corpse.getTimeOfDeath().toEpochMilliUtc(),
                corpse.getEntityUniqueIdentifier(),
                corpse.getEntityType(),
                corpse.getTameableOwnerUniqueIdentifier(),
                corpse.getPetSerializedComponentName(),
                corpse.getCollarColor());
    }

    @Contract("_ -> new")
    private @NotNull PlayerCorpseDto fromPlayerCorpseEntity(@NotNull PlayerCorpseClueRow row) {
        ClueColumns clue = row.clue();
        return PlayerCorpseDto.of(
                clue.investigationUuid(),
                row.ownerEntityUniqueIdentifier(), // entityUniqueIdentifier
                clue.clueUniqueIdentifier(),
                TimestampDto.of(row.timeOfDeathEpochMs()),
                clue.location(),
                clue.name(),
                Skins.of(row.skinValue(), row.skinSignature())
        );
    }

    @Contract("_ -> new")
    private @NotNull TameableCorpseDto fromTameableCorpseEntity(@NotNull TameableCorpseClueRow row) {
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
    public @NotNull String getModuleName() {
        return "CorpseClues";
    }
}
