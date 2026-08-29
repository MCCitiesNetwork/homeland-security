package net.democracycraft.homelandSecurity.internal.data.repository;

import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.homelandSecurity.api.service.dto.ClueDiscoveryType;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * MySQL-backed implementation of {@link InvestigationProgressRepository}.
 * <p>
 * Persists investigation progress sessions to database tables:
 * - investigation_progress_sessions (main session data)
 * - investigation_session_clues (clue discovery tracking)
 * - investigation_session_awards (award audit trail)
 * <p>
 * Uses async CompletableFuture-based operations for non-blocking database I/O
 * following DemocracyLib patterns (similar to DetectivesModule).
 */
public class MySqlInvestigationProgressRepository implements InvestigationProgressRepository {

    private final DatabaseBootstrap databaseBootstrap;

    public MySqlInvestigationProgressRepository(@NotNull MySQLManager mysql, @NotNull DatabaseBootstrap databaseBootstrap) {
        this.databaseBootstrap = databaseBootstrap;
    }

    @Override
    public @NotNull CompletableFuture<Void> saveSession(@NotNull InvestigationProgressSessionDto session) {
        var entity = InvestigationProgressSessionsTableDaoImpl.builder()
                .sessionId(session.sessionId())
                .investigationId(session.investigationId())
                .detectiveId(session.playerId())
                .points(session.points())
                .cluesFound(session.cluesFound())
                .status(session.status())
                .startedAtEpochMs(session.startedAt())
                .updatedAtEpochMs(session.updatedAt())
                .endedAtEpochMs(session.endedAt())
                .build();

        // saveAsync upserts by primary key (session_id), so the row is written in one call - no
        // delete-then-insert window in which a crash could lose the session.
        return databaseBootstrap.getInvestigationProgressSessionsDaoRepository()
                .saveAsync(entity)
                .thenCompose(ignored -> databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                        .findByColumnAsync("session_id", session.sessionId()))
                .thenCompose(existingClues -> {
                    // One fetch, diff in memory per type: brushing and scanning are separate acts,
                    // so a clue may need a row for each.
                    Set<UUID> storedBrushed = clueIdsOfType(existingClues, ClueDiscoveryType.BRUSHED);
                    Set<UUID> storedScanned = clueIdsOfType(existingClues, ClueDiscoveryType.SCANNED);

                    List<CompletableFuture<?>> inserts = new ArrayList<>();
                    for (UUID clueId : session.processedClueIds()) {
                        if (!storedBrushed.contains(clueId)) {
                            inserts.add(insertClueRow(session.sessionId(), clueId, ClueDiscoveryType.BRUSHED, session.updatedAt()));
                        }
                    }
                    for (UUID clueId : session.scannedClueIds()) {
                        if (!storedScanned.contains(clueId)) {
                            inserts.add(insertClueRow(session.sessionId(), clueId, ClueDiscoveryType.SCANNED, session.updatedAt()));
                        }
                    }
                    return CompletableFuture.allOf(inserts.toArray(new CompletableFuture[0]));
                });
    }

    private @NotNull CompletableFuture<?> insertClueRow(
            @NotNull UUID sessionId,
            @NotNull UUID clueId,
            @NotNull ClueDiscoveryType type,
            long discoveredAtEpochMs
    ) {
        return databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                .saveAsync(InvestigationSessionCluesTableDaoImpl.builder()
                        .entryId(UUID.randomUUID())
                        .sessionId(sessionId)
                        .clueId(clueId)
                        .discoveryType(type.getId())
                        .discoveredAtEpochMs(discoveredAtEpochMs)
                        .build());
    }

    /**
     * Extracts the clue ids of one discovery type. Rows written before the type existed default to
     * {@code BRUSHED}, which is what the single-set model used to mean.
     */
    private static @NotNull Set<UUID> clueIdsOfType(
            @NotNull Collection<InvestigationSessionCluesTableDao> rows,
            @NotNull ClueDiscoveryType type
    ) {
        return rows.stream()
                .filter(row -> {
                    String storedType = row.getDiscoveryType();
                    if (storedType == null) {
                        return type == ClueDiscoveryType.BRUSHED;
                    }
                    return storedType.equals(type.getId());
                })
                .map(InvestigationSessionCluesTableDao::getClueId)
                .collect(Collectors.toSet());
    }

    @Override
    public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> loadSession(@NotNull UUID sessionId) {
        return databaseBootstrap.getInvestigationProgressSessionsDaoRepository()
                .findByColumnAsync("session_id", sessionId)
                .thenCompose(list -> {
                    if (list.isEmpty()) return CompletableFuture.completedFuture(Optional.empty());
                    InvestigationProgressSessionsTableDao dao = list.getFirst();
                    // Load clues
                    return databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                            .findByColumnAsync("session_id", sessionId)
                            .thenApply(clues -> {
                                InvestigationProgressSessionDto dto = new InvestigationProgressSessionDto(
                                        dao.getSessionId(),
                                        dao.getInvestigationId(),
                                        dao.getDetectiveId(),
                                        dao.getPoints(),
                                        dao.getCluesFound(),
                                        clueIdsOfType(clues, ClueDiscoveryType.BRUSHED),
                                        clueIdsOfType(clues, ClueDiscoveryType.SCANNED),
                                        dao.getStatus(),
                                        dao.getStartedAtEpochMs(),
                                        dao.getUpdatedAtEpochMs(),
                                        dao.getEndedAtEpochMs()
                                );
                                return Optional.of(dto);
                            });
                });
    }

    @Override
    public @NotNull CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId) {
        // Delete clues and awards first, then session row
        return databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                .findByColumnAsync("session_id", sessionId)
                .thenCompose(clueDaos -> {
                    List<CompletableFuture<Boolean>> futures = new ArrayList<>();
                    for (var dao : clueDaos) {
                        futures.add(databaseBootstrap.getInvestigationSessionCluesDaoRepository().deleteAsync(dao));
                    }
                    return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
                })
                .thenCompose(ignored -> databaseBootstrap.getInvestigationSessionAwardsDaoRepository()
                        .findByColumnAsync("session_id", sessionId))
                .thenCompose(awardDaos -> {
                    List<CompletableFuture<Boolean>> futures = new ArrayList<>();
                    for (var dao : awardDaos) {
                        futures.add(databaseBootstrap
                                .getInvestigationSessionAwardsDaoRepository()
                                .deleteAsync(dao)
                        );
                    }
                    return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
                })
                .thenCompose(ignored -> databaseBootstrap.getInvestigationProgressSessionsDaoRepository()
                        .findByColumnAsync("session_id", sessionId))
                .thenCompose(list -> {
                    if (list.isEmpty()) return CompletableFuture.completedFuture(null);
                    return databaseBootstrap
                            .getInvestigationProgressSessionsDaoRepository()
                            .deleteAsync(list.getFirst()
                            );
                });
    }

    @Override
    public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listByInvestigation(@NotNull UUID investigationId) {
        return databaseBootstrap.getInvestigationProgressSessionsDaoRepository()
                .findByColumnAsync("investigation_id", investigationId)
                .thenCompose(list -> {
                    List<CompletableFuture<InvestigationProgressSessionDto>> futures = new ArrayList<>();
                    for (InvestigationProgressSessionsTableDao dao : list) {
                        CompletableFuture<InvestigationProgressSessionDto> fut = databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                                .findByColumnAsync("session_id", dao.getSessionId())
                                .thenApply(clues -> {
                                    return new InvestigationProgressSessionDto(
                                            dao.getSessionId(),
                                            dao.getInvestigationId(),
                                            dao.getDetectiveId(),
                                            dao.getPoints(),
                                            dao.getCluesFound(),
                                            clueIdsOfType(clues, ClueDiscoveryType.BRUSHED),
                                            clueIdsOfType(clues, ClueDiscoveryType.SCANNED),
                                            dao.getStatus(),
                                            dao.getStartedAtEpochMs(),
                                            dao.getUpdatedAtEpochMs(),
                                            dao.getEndedAtEpochMs()
                                    );
                                });
                        futures.add(fut);
                    }
                    return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                            .thenApply(v -> futures.stream().map(CompletableFuture::join).toList());
                });
    }

    @Override
    public @NotNull CompletableFuture<Void> saveClueDiscovery(
            @NotNull UUID sessionId,
            @NotNull UUID clueId,
            @NotNull ClueDiscoveryType discoveryType,
            long discoveredAtEpochMs
    ) {
        return databaseBootstrap.getInvestigationSessionCluesDaoRepository()
                .findByColumnAsync("session_id", sessionId)
                .thenCompose(list -> {
                    // Existence is per type: a brushed clue may still need its scanned row.
                    if (clueIdsOfType(list, discoveryType).contains(clueId)) {
                        return CompletableFuture.completedFuture(null);
                    }
                    return insertClueRow(sessionId, clueId, discoveryType, discoveredAtEpochMs).thenApply(i -> null);
                });
    }

    @Override
    public @NotNull CompletableFuture<Void> logAward(@NotNull UUID sessionId, int amount, String reason, long epochMs) {
        var entity = InvestigationSessionAwardsTableDaoImpl.builder()
                .awardId(UUID.randomUUID())
                .sessionId(sessionId)
                .amount(amount)
                .reason(reason)
                .awardedAtEpochMs(epochMs)
                .build();

        return databaseBootstrap.getInvestigationSessionAwardsDaoRepository()
                .saveAsync(entity)
                .thenApply(ignored -> null);
    }

    @Override
    public CompletableFuture<Void> deleteByInvestigation(@NotNull UUID investigationId) {
        return databaseBootstrap.getInvestigationProgressSessionsDaoRepository()
                .findByColumnAsync("investigation_id", investigationId)
                .thenCompose(list -> {
                    List<CompletableFuture<Boolean>> futures = new ArrayList<>();
                    for (InvestigationProgressSessionsTableDao dao : list) {
                        UUID sessionId = dao.getSessionId();
                        futures.add(deleteSession(sessionId));
                    }
                    return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
                });
    }
}




