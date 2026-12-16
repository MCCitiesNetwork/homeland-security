package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.ClueDiscoveryType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.SqlChunks;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

/**
 * MySQL-backed implementation of {@link InvestigationProgressRepository}.
 * <p>
 * Persists investigation progress sessions to database tables:
 * - InvestigationProgressSession (main session data)
 * - InvestigationSessionClue (clue discovery tracking)
 * - InvestigationSessionAward (award audit trail)
 * <p>
 * Reading many sessions costs one query for the sessions and one for their clues, never one per
 * session: boot restores every open case at once.
 */
public class MySqlInvestigationProgressRepository implements InvestigationProgressRepository {

    private final @NotNull HomelandDatabase database;

    public MySqlInvestigationProgressRepository(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    @Override
    public @NotNull CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session) {
        // The session is upserted by its id and its new clues added in one transaction, so there is
        // no delete-then-insert window in which a crash could lose the session. Batched: the read of
        // the stored clues sends the upsert first, and the new clues go together.
        return database.batchTransaction(sql -> write(sql, session));
    }

    @Override
    public @NotNull CompletableFuture<Boolean> saveSessionIfStored(
            @NotNull InvestigationProgressSessionDto session,
            @NotNull List<Integer> awards,
            @NotNull String reason
    ) {
        // The check and the save are one transaction on HomelandDatabase's writer, a single thread, so
        // a delete of the case's progress is either wholly before it, and nothing is written, or
        // wholly after it. The check takes no row lock: with more than one writer, the save would
        // bring back a session that was deleted between the two.
        AtomicBoolean stored = new AtomicBoolean();
        return database.batchTransaction(sql -> {
            if (sql.getMapper(InvestigationProgressSessionMapper.class).select(session.sessionId()).isEmpty()) {
                return;
            }
            stored.set(true);
            write(sql, session);
            InvestigationSessionAwardMapper rows = sql.getMapper(InvestigationSessionAwardMapper.class);
            awards.forEach(amount -> rows.insert(awardRow(session.sessionId(), amount, reason, session.updatedAt())));
        }).thenApply(_ -> stored.get());
    }

    /** Upserts the session and brings its stored clues in line with it. */
    private static void write(@NotNull SqlSession sql, @NotNull InvestigationProgressSessionDto session) {
        InvestigationProgressSessionEntity row = new InvestigationProgressSessionEntity(
                session.sessionId(),
                session.investigationId(),
                session.playerId(),
                session.points(),
                session.cluesFound(),
                session.status(),
                session.startedAt(),
                session.updatedAt(),
                session.endedAt().isPresent() ? Long.valueOf(session.endedAt().getAsLong()) : null);
        sql.getMapper(InvestigationProgressSessionMapper.class).upsert(row);
        InvestigationSessionClueMapper clues = sql.getMapper(InvestigationSessionClueMapper.class);

        // One fetch, diff in memory per type: brushing and scanning are separate acts, so a
        // clue may need a row for each.
        List<InvestigationSessionClueEntity> stored = clues.selectBySession(session.sessionId());
        Set<UUID> storedBrushed = clueIdsOfType(stored, ClueDiscoveryType.BRUSHED);
        Set<UUID> storedScanned = clueIdsOfType(stored, ClueDiscoveryType.SCANNED);
        for (UUID clueId : session.processedClueIds()) {
            if (!storedBrushed.contains(clueId)) {
                clues.insert(clueRow(session.sessionId(), clueId, ClueDiscoveryType.BRUSHED, session.updatedAt()));
            }
        }
        for (UUID clueId : session.scannedClueIds()) {
            if (!storedScanned.contains(clueId)) {
                clues.insert(clueRow(session.sessionId(), clueId, ClueDiscoveryType.SCANNED, session.updatedAt()));
            }
        }
        // A clue the session no longer counts as brushed: a search that was called off took its
        // item back, so it is buried again. Left stored, it came back with the session at boot.
        stored.stream()
                .filter(entry -> isOfType(entry, ClueDiscoveryType.BRUSHED))
                .filter(entry -> !session.processedClueIds().contains(entry.clueId()))
                .forEach(entry -> clues.deleteEntry(entry.entryId()));
    }

    private static @NotNull InvestigationSessionClueEntity clueRow(
            @NotNull UUID sessionId,
            @NotNull UUID clueId,
            @NotNull ClueDiscoveryType type,
            long discoveredAtEpochMs
    ) {
        return new InvestigationSessionClueEntity(UUID.randomUUID(), sessionId, clueId, type.id(), discoveredAtEpochMs);
    }

    /**
     * Extracts the clue ids of one discovery type. Rows written before the type existed default to
     * {@code BRUSHED}, which is what the single-set model used to mean.
     */
    private static @NotNull Set<UUID> clueIdsOfType(
            @NotNull Collection<InvestigationSessionClueEntity> rows,
            @NotNull ClueDiscoveryType type
    ) {
        return rows.stream()
                .filter(row -> isOfType(row, type))
                .map(InvestigationSessionClueEntity::clueId)
                .collect(Collectors.toSet());
    }

    private static boolean isOfType(@NotNull InvestigationSessionClueEntity row, @NotNull ClueDiscoveryType type) {
        String storedType = row.discoveryType();
        if (storedType == null) {
            return type == ClueDiscoveryType.BRUSHED;
        }
        return storedType.equals(type.id());
    }

    private static @NotNull InvestigationProgressSessionDto toDto(
            @NotNull InvestigationProgressSessionEntity row,
            @NotNull Collection<InvestigationSessionClueEntity> clues
    ) {
        Long ended = row.endedAtEpochMs();
        return new InvestigationProgressSessionDto(
                row.sessionId(),
                row.investigationId(),
                row.detectiveId(),
                row.points(),
                row.cluesFound(),
                clueIdsOfType(clues, ClueDiscoveryType.BRUSHED),
                clueIdsOfType(clues, ClueDiscoveryType.SCANNED),
                row.status(),
                row.startedAtEpochMs(),
                row.updatedAtEpochMs(),
                ended == null ? OptionalLong.empty() : OptionalLong.of(ended)
        );
    }

    @Override
    public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId) {
        return database.query(sql -> sql.getMapper(InvestigationProgressSessionMapper.class).select(sessionId)
                .map(row -> toDto(row, sql.getMapper(InvestigationSessionClueMapper.class).selectBySession(sessionId))));
    }

    @Override
    public @NotNull CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId) {
        // Clues and awards first, then the session row, all in one transaction.
        AtomicBoolean deleted = new AtomicBoolean();
        return database.transaction(sql -> {
            sql.getMapper(InvestigationSessionClueMapper.class).deleteBySession(sessionId);
            sql.getMapper(InvestigationSessionAwardMapper.class).deleteBySession(sessionId);
            deleted.set(sql.getMapper(InvestigationProgressSessionMapper.class).delete(sessionId) > 0);
        }).thenApply(_ -> deleted.get());
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigation(@NotNull UUID investigationId) {
        return listByInvestigations(List.of(investigationId));
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigations(
            @NotNull Collection<UUID> investigationIds
    ) {
        return listWithClues(investigationIds, InvestigationProgressSessionMapper::selectByInvestigations);
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listActiveByInvestigations(
            @NotNull Collection<UUID> investigationIds
    ) {
        return listWithClues(investigationIds, InvestigationProgressSessionMapper::selectActiveByInvestigations);
    }

    /** The sessions {@code select} finds for these cases, a chunk at a time, each with its clues. */
    private @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listWithClues(
            @NotNull Collection<UUID> investigationIds,
            @NotNull BiFunction<InvestigationProgressSessionMapper, List<UUID>, List<InvestigationProgressSessionEntity>> select
    ) {
        return database.query(sql -> {
            InvestigationProgressSessionMapper sessions = sql.getMapper(InvestigationProgressSessionMapper.class);
            InvestigationSessionClueMapper clues = sql.getMapper(InvestigationSessionClueMapper.class);

            List<InvestigationProgressSessionEntity> rows = new ArrayList<>();
            for (List<UUID> chunk : SqlChunks.of(investigationIds)) {
                rows.addAll(select.apply(sessions, chunk));
            }

            List<UUID> sessionIds = rows.stream().map(InvestigationProgressSessionEntity::sessionId).toList();
            Map<UUID, List<InvestigationSessionClueEntity>> cluesBySession = SqlChunks.of(sessionIds).stream()
                    .flatMap(chunk -> clues.selectBySessions(chunk).stream())
                    .collect(Collectors.groupingBy(InvestigationSessionClueEntity::sessionId));

            List<InvestigationProgressSessionDto> found = new ArrayList<>();
            for (InvestigationProgressSessionEntity row : rows) {
                found.add(toDto(row, cluesBySession.getOrDefault(row.sessionId(), List.of())));
            }
            return found;
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> saveClueDiscovery(
            @NotNull UUID sessionId,
            @NotNull UUID clueId,
            @NotNull ClueDiscoveryType discoveryType,
            long discoveredAtEpochMs
    ) {
        return database.update(InvestigationSessionClueMapper.class, clues -> {
            // Existence is per type: a brushed clue may still need its scanned row.
            if (!clues.exists(sessionId, clueId, discoveryType.id())) {
                clues.insert(clueRow(sessionId, clueId, discoveryType, discoveredAtEpochMs));
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> logAward(@NotNull UUID sessionId, int amount, @NotNull String reason, long epochMs) {
        InvestigationSessionAwardEntity row = awardRow(sessionId, amount, reason, epochMs);
        return database.update(InvestigationSessionAwardMapper.class, awards -> awards.insert(row));
    }

    private static @NotNull InvestigationSessionAwardEntity awardRow(
            @NotNull UUID sessionId, int amount, @NotNull String reason, long epochMs) {
        return new InvestigationSessionAwardEntity(UUID.randomUUID(), sessionId, amount, reason, epochMs);
    }

    @Override
    public @NotNull CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId) {
        // Clues and awards are found through their sessions, so the sessions go last.
        return database.transaction(sql -> {
            sql.getMapper(InvestigationSessionClueMapper.class).deleteByInvestigation(investigationId);
            sql.getMapper(InvestigationSessionAwardMapper.class).deleteByInvestigation(investigationId);
            sql.getMapper(InvestigationProgressSessionMapper.class).deleteByInvestigation(investigationId);
        });
    }
}
