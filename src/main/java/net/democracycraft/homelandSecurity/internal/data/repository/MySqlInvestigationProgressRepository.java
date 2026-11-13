package net.democracycraft.homelandSecurity.internal.data.repository;

import net.democracycraft.homelandSecurity.api.service.dto.ClueDiscoveryType;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.SqlChunks;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationProgressSessionRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionAwardRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationProgressSessionMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionAwardMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionClueMapper;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * - investigation_progress_sessions (main session data)
 * - investigation_session_clues (clue discovery tracking)
 * - investigation_session_awards (award audit trail)
 * <p>
 * Reading many sessions costs one query for the sessions and one for their clues, never one per
 * session: boot restores every open case at once.
 */
public class MySqlInvestigationProgressRepository implements InvestigationProgressRepository {

    private final HomelandDatabase database;

    public MySqlInvestigationProgressRepository(@NotNull HomelandDatabase database) {
        this.database = database;
    }

    @Override
    public @NotNull CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session) {
        InvestigationProgressSessionRow row = new InvestigationProgressSessionRow(
                session.sessionId(),
                session.investigationId(),
                session.playerId(),
                session.points(),
                session.cluesFound(),
                session.status(),
                session.startedAt(),
                session.updatedAt(),
                session.endedAt());

        // The session is upserted by its id and its new clues added in one transaction, so there is
        // no delete-then-insert window in which a crash could lose the session. Batched: the read of
        // the stored clues sends the upsert first, and the new clues go together.
        return database.batchTransaction(sql -> {
            sql.getMapper(InvestigationProgressSessionMapper.class).upsert(row);
            InvestigationSessionClueMapper clues = sql.getMapper(InvestigationSessionClueMapper.class);

            // One fetch, diff in memory per type: brushing and scanning are separate acts, so a
            // clue may need a row for each.
            List<InvestigationSessionClueRow> stored = clues.selectBySession(session.sessionId());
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
        });
    }

    private static @NotNull InvestigationSessionClueRow clueRow(
            @NotNull UUID sessionId,
            @NotNull UUID clueId,
            @NotNull ClueDiscoveryType type,
            long discoveredAtEpochMs
    ) {
        return new InvestigationSessionClueRow(UUID.randomUUID(), sessionId, clueId, type.getId(), discoveredAtEpochMs);
    }

    /**
     * Extracts the clue ids of one discovery type. Rows written before the type existed default to
     * {@code BRUSHED}, which is what the single-set model used to mean.
     */
    private static @NotNull Set<UUID> clueIdsOfType(
            @NotNull Collection<InvestigationSessionClueRow> rows,
            @NotNull ClueDiscoveryType type
    ) {
        return rows.stream()
                .filter(row -> {
                    String storedType = row.discoveryType();
                    if (storedType == null) {
                        return type == ClueDiscoveryType.BRUSHED;
                    }
                    return storedType.equals(type.getId());
                })
                .map(InvestigationSessionClueRow::clueId)
                .collect(Collectors.toSet());
    }

    private static @NotNull InvestigationProgressSessionDto toDto(
            @NotNull InvestigationProgressSessionRow row,
            @NotNull Collection<InvestigationSessionClueRow> clues
    ) {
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
                row.endedAtEpochMs()
        );
    }

    @Override
    public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId) {
        return database.query(sql -> {
            InvestigationProgressSessionRow row = sql.getMapper(InvestigationProgressSessionMapper.class).select(sessionId);
            if (row == null) {
                return Optional.empty();
            }
            return Optional.of(toDto(row, sql.getMapper(InvestigationSessionClueMapper.class).selectBySession(sessionId)));
        });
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
            @NotNull BiFunction<InvestigationProgressSessionMapper, List<UUID>, List<InvestigationProgressSessionRow>> select
    ) {
        return database.query(sql -> {
            InvestigationProgressSessionMapper sessions = sql.getMapper(InvestigationProgressSessionMapper.class);
            InvestigationSessionClueMapper clues = sql.getMapper(InvestigationSessionClueMapper.class);

            List<InvestigationProgressSessionRow> rows = new ArrayList<>();
            for (List<UUID> chunk : SqlChunks.of(investigationIds)) {
                rows.addAll(select.apply(sessions, chunk));
            }

            Map<UUID, List<InvestigationSessionClueRow>> cluesBySession = new HashMap<>();
            List<UUID> sessionIds = rows.stream().map(InvestigationProgressSessionRow::sessionId).toList();
            for (List<UUID> chunk : SqlChunks.of(sessionIds)) {
                for (InvestigationSessionClueRow clue : clues.selectBySessions(chunk)) {
                    cluesBySession.computeIfAbsent(clue.sessionId(), _ -> new ArrayList<>()).add(clue);
                }
            }

            List<InvestigationProgressSessionDto> found = new ArrayList<>();
            for (InvestigationProgressSessionRow row : rows) {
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
            if (!clues.exists(sessionId, clueId, discoveryType.getId())) {
                clues.insert(clueRow(sessionId, clueId, discoveryType, discoveredAtEpochMs));
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> logAward(@NotNull UUID sessionId, int amount, String reason, long epochMs) {
        InvestigationSessionAwardRow row = new InvestigationSessionAwardRow(
                UUID.randomUUID(), sessionId, amount, reason, epochMs);
        return database.update(InvestigationSessionAwardMapper.class, awards -> awards.insert(row));
    }

    @Override
    public CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId) {
        // Clues and awards are found through their sessions, so the sessions go last.
        return database.transaction(sql -> {
            sql.getMapper(InvestigationSessionClueMapper.class).deleteByInvestigation(investigationId);
            sql.getMapper(InvestigationSessionAwardMapper.class).deleteByInvestigation(investigationId);
            sql.getMapper(InvestigationProgressSessionMapper.class).deleteByInvestigation(investigationId);
        });
    }
}
