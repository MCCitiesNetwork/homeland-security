package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.internal.data.repository.InvestigationProgressRepository;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.data.repository.InvestigationProgressRepositoryNoop;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory implementation of {@link InvestigationProgressManager}.
 * <p>
 * The manager keeps a live session per investigation/player pair, mirrors point updates
 * back into the investigation detective progress, and deduplicates clue counting per
 * investigation.
 */
public class InvestigationProgressManagerImp implements InvestigationProgressManager {

	private final ConcurrentMap<UUID, ProgressSession> sessionsById = new ConcurrentHashMap<>();
	private final ConcurrentMap<SessionKey, UUID> activeSessionsByKey = new ConcurrentHashMap<>();
	private final ConcurrentMap<UUID, Set<UUID>> processedCluesByInvestigation = new ConcurrentHashMap<>();

	private final ConcurrentMap<UUID, CompletableFuture<Void>> pendingSaves = new ConcurrentHashMap<>();

	public InvestigationProgressManagerImp() {
	}

	// Persistence repository (defaults to noop until database is ready)
	private InvestigationProgressRepository progressRepository = new InvestigationProgressRepositoryNoop();

	/**
	 * Allows injecting a persistence repository implementation (MySQL) when the DB is initialized.
	 */
	public void setProgressRepository(@NotNull InvestigationProgressRepository repository) {
		this.progressRepository = repository;
	}

	@Override
	public @NotNull CompletableFuture<InvestigationProgressSessionDto> startSession(@NotNull UUID investigationId, @NotNull UUID playerId) {
		try {
			ProgressSession existing = getActiveSessionModel(investigationId, playerId).orElse(null);
			if (existing != null) {
				return CompletableFuture.completedFuture(existing.snapshot());
			}

			Investigation<?, ?> investigation = requireInvestigation(investigationId);
			int startingPoints = investigation.getDetectiveProgress(playerId);
			long now = System.currentTimeMillis();

			ProgressSession session = new ProgressSession(
					UUID.randomUUID(),
					investigationId,
					playerId,
					startingPoints,
					now
			);

			sessionsById.put(session.sessionId, session);
			activeSessionsByKey.put(new SessionKey(investigationId, playerId), session.sessionId);

			syncInvestigationProgress(investigationId, playerId, startingPoints);
			// Persist at creation: without this a restart before the first award loses the
			// session entirely, including the startedAt the inactivity rules run on.
			persistAsync(session);
			return CompletableFuture.completedFuture(session.snapshot());
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> getSession(@NotNull UUID sessionId) {
		ProgressSession session = sessionsById.get(sessionId);
		return CompletableFuture.completedFuture(Optional.ofNullable(session).map(ProgressSession::snapshot));
	}

	@Override
	public @NotNull CompletableFuture<Optional<InvestigationProgressSessionDto>> getActiveSession(@NotNull UUID investigationId, @NotNull UUID playerId) {
		return CompletableFuture.completedFuture(getActiveSessionModel(investigationId, playerId).map(ProgressSession::snapshot));
	}

	@Override
	public @NotNull CompletableFuture<Integer> getPoints(@NotNull UUID investigationId) {
		// Only active sessions count: a timed-out session of a dropped detective plus their
		// re-claimed session would otherwise double-count the same mirrored progress.
		List<ProgressSession> matchingSessions = sessionsById.values().stream()
				.filter(session -> session.investigationId.equals(investigationId))
				.filter(ProgressSession::isActive)
				.toList();

		if (!matchingSessions.isEmpty()) {
			int total = matchingSessions.stream().mapToInt(ProgressSession::getPoints).sum();
			return CompletableFuture.completedFuture(total);
		}

		try {
			Investigation<?, ?> investigation = pluginInvestigationManager().getInvestigation(investigationId);
			if (investigation == null) {
				return CompletableFuture.completedFuture(0);
			}
			int total = investigation.getDetectives().stream()
					.mapToInt(PoliceRole::getProgress)
					.sum();
			return CompletableFuture.completedFuture(total);
		} catch (Exception ignored) {
			return CompletableFuture.completedFuture(0);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> getPoints(@NotNull UUID investigationId, @NotNull UUID playerId) {
		ProgressSession session = findLatestSession(investigationId, playerId).orElse(null);
		if (session != null) {
			return CompletableFuture.completedFuture(session.getPoints());
		}

		int fallback = 0;
		try {
			Investigation<?, ?> investigation = pluginInvestigationManager().getInvestigation(investigationId);
			if (investigation != null) {
				fallback = investigation.getDetectiveProgress(playerId);
			}
		} catch (Exception ignored) {
			// Fallback remains 0 when the investigation manager is unavailable.
		}
		return CompletableFuture.completedFuture(fallback);
	}

	@Override
	public @NotNull CompletableFuture<Integer> getClues(@NotNull UUID investigationId) {
		Set<UUID> clues = processedCluesByInvestigation.get(investigationId);
		return CompletableFuture.completedFuture(clues == null ? 0 : clues.size());
	}

	@Override
	public @NotNull CompletableFuture<Integer> getClues(@NotNull UUID investigationId, @NotNull UUID playerId) {
		ProgressSession session = findLatestSession(investigationId, playerId).orElse(null);
		return CompletableFuture.completedFuture(session == null ? 0 : session.getCluesFound());
	}

	@Override
	public @NotNull CompletableFuture<Integer> setPoints(@NotNull UUID investigationId, @NotNull UUID playerId, int points) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			int sanitized = Math.max(0, points);
			session.setPoints(sanitized);
			syncInvestigationProgress(investigationId, playerId, sanitized);
			persistAsync(session);
			return CompletableFuture.completedFuture(sanitized);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> addPoints(@NotNull UUID investigationId, @NotNull UUID playerId, int amount, @NotNull String reason) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			int newPoints = session.addPoints(amount);
			syncInvestigationProgress(investigationId, playerId, newPoints);
			persistAsync(session);
			logAwardAsync(session.sessionId, amount, reason);
			return CompletableFuture.completedFuture(newPoints);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> addClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			boolean added = session.addClue(clueId, processedCluesByInvestigation.computeIfAbsent(investigationId, ignored -> ConcurrentHashMap.newKeySet()));
			if (added) {
				persistAsync(session);
			}
			return CompletableFuture.completedFuture(added);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> addPoints(@NotNull UUID sessionId, int amount, @NotNull String reason) {
		try {
			ProgressSession session = requireSession(sessionId);
			int newPoints = session.addPoints(amount);
			syncInvestigationProgress(session.investigationId, session.playerId, newPoints);
			persistAsync(session);
			logAwardAsync(sessionId, amount, reason);
			return CompletableFuture.completedFuture(newPoints);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> addClue(@NotNull UUID sessionId, @NotNull UUID clueId) {
		try {
			ProgressSession session = requireSession(sessionId);
			boolean added = session.addClue(clueId, processedCluesByInvestigation.computeIfAbsent(session.investigationId, ignored -> ConcurrentHashMap.newKeySet()));
			if (added) {
				persistAsync(session);
			}
			return CompletableFuture.completedFuture(added);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Void> saveSession(@NotNull UUID sessionId) {
		try {
			ProgressSession session = requireSession(sessionId);
			session.touch();
			// Persist asynchronously via repository
			return progressRepository.saveSession(session.snapshot())
				.exceptionally(ex -> {
					// Log and swallow to avoid breaking game flow
					StyledLog.warn(HomelandSecurity.getInstance().getComponentLogger(), "Progress", "Failed to persist progress session " + sessionId + ": " + ex.getMessage());
					return null;
				});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	/**
	 * Fire-and-forget audit entry: records why each point award happened in
	 * {@code investigation_session_awards}. The award trail is the only place the per-award
	 * reason/amount breakdown exists; the session row only stores totals.
	 */
	private void logAwardAsync(@NotNull UUID sessionId, int amount, @NotNull String reason) {
		progressRepository.logAward(sessionId, amount, reason, System.currentTimeMillis())
				.exceptionally(ex -> {
					HomelandSecurity.getInstance().getLogger()
							.warning("Failed to log award for session " + sessionId + ": " + ex.getMessage());
					return null;
				});
	}

	/**
	 * Fire-and-forget persistence, serialized per session to avoid overlapping
	 * find/delete/insert cycles against the same row (see MySqlInvestigationProgressRepository#saveSession).
	 */
	private void persistAsync(@NotNull ProgressSession session) {
		UUID sessionId = session.sessionId;
		pendingSaves.compute(sessionId, (_, previous) -> {
			CompletableFuture<Void> chainedAfter = previous != null ? previous : CompletableFuture.completedFuture(null);
			return chainedAfter
					.exceptionally(ignored -> null) // don't let a prior failure block the next save
					.thenCompose(ignored -> progressRepository.saveSession(session.snapshot()))
					.exceptionally(ex -> {
						HomelandSecurity.getInstance().getLogger()
								.warning("Failed to auto-persist progress session " + sessionId + ": " + ex.getMessage());
						return null;
					});
		});
	}

	@Override
	public @NotNull CompletableFuture<Void> restoreSession(@NotNull UUID sessionId) {
		try {
			// Attempt to load from repository and restore into memory
			return progressRepository.loadSession(sessionId).thenAccept(optional -> {
				if (optional.isPresent()) {
					InvestigationProgressSessionDto dto = optional.get();
					rehydrate(createSessionFromDto(dto));
				} else {
					// If not found in persistence, ensure in-memory session exists and restore state
					ProgressSession session = requireSession(sessionId);
					session.restoreIfPossible();
					rehydrate(session);
				}
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Void> restoreSessionsForInvestigation(@NotNull UUID investigationId) {
		try {
			return progressRepository.listByInvestigation(investigationId).thenAccept(persistedSessions -> {
				for (InvestigationProgressSessionDto dto : persistedSessions) {
					ProgressSession session = createSessionFromDto(dto);

					// Terminal sessions are history: rehydrating one would hand a demoted or solved case
					// back its old clock, and the inactivity sweep would immediately demote it again.
					if (!session.isActive()) {
						continue;
					}

					rehydrate(session);
				}
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	/**
	 * Places a session back into the in-memory indexes and mirrors its points onto the investigation.
	 * <p>
	 * The processed clue set is rebuilt as well: it is the per-investigation deduplication set consulted
	 * by {@link #addClue(UUID, UUID, UUID)}, so skipping it would let an already discovered clue be
	 * counted a second time after a restart.
	 */
	private void rehydrate(@NotNull ProgressSession session) {
		sessionsById.put(session.sessionId, session);
		activeSessionsByKey.put(new SessionKey(session.investigationId, session.playerId), session.sessionId);
		processedCluesByInvestigation
				.computeIfAbsent(session.investigationId, ignored -> ConcurrentHashMap.newKeySet())
				.addAll(session.processedClueIds);
		syncInvestigationProgress(session.investigationId, session.playerId, session.getPoints());
	}

	@Override
	public @NotNull CompletableFuture<Void> closeSession(@NotNull UUID sessionId, @NotNull SessionStatus finalStatus) {
		try {
			ProgressSession session = requireSession(sessionId);
			session.close(finalStatus);
			activeSessionsByKey.remove(new SessionKey(session.investigationId, session.playerId), session.sessionId);
			pendingSaves.remove(sessionId);
			// Persist closure
			return progressRepository.saveSession(session.snapshot()).exceptionally(ex -> {
				StyledLog.warn(HomelandSecurity.getInstance().getComponentLogger(), "Progress", "Failed to persist closed session " + sessionId + ": " + ex.getMessage());
				return null;
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> deleteSession(@NotNull UUID sessionId) {
		try {
			ProgressSession session = sessionsById.remove(sessionId);
			if (session != null) {
				activeSessionsByKey.remove(new SessionKey(session.investigationId, session.playerId), session.sessionId);
				// Remove processed clues mapping if no other sessions exist for this investigation
				boolean anyRemaining = sessionsById.values().stream().anyMatch(s -> s.investigationId.equals(session.investigationId));
				if (!anyRemaining) {
					processedCluesByInvestigation.remove(session.investigationId);
				}

				pendingSaves.remove(sessionId);
			}
			// Delete from persistence as well
			return progressRepository.deleteSession(sessionId).exceptionally(ex -> {
				StyledLog.warn(HomelandSecurity.getInstance().getComponentLogger(), "Progress", "Failed to delete persisted session " + sessionId + ": " + ex.getMessage());
				return null;
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Void> deleteAllProgressForInvestigation(@NotNull UUID investigationId) {
		try {
			// Remove all session entries for the investigation
			sessionsById.values().removeIf(session -> session.investigationId.equals(investigationId));
			// Remove any active session keys for this investigation
			activeSessionsByKey.keySet().removeIf(key -> key.investigationId.equals(investigationId));
			// Remove processed clues map
			processedCluesByInvestigation.remove(investigationId);
			// Delete persisted rows
			return progressRepository.deleteByInvestigation(investigationId).exceptionally(ex -> {
				StyledLog.warn(HomelandSecurity.getInstance().getComponentLogger(), "Progress", "Failed to delete persisted sessions for investigation " + investigationId + ": " + ex.getMessage());
				return null;
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

    /**
     * Create an in-memory ProgressSession from a persisted DTO
     */
    private @NotNull ProgressSession createSessionFromDto(@NotNull InvestigationProgressSessionDto dto) {
        ProgressSession session = new ProgressSession(dto.sessionId(), dto.investigationId(), dto.playerId(), dto.points(), dto.startedAt());
        // Populate processed clues and counters
        session.processedClueIds.addAll(dto.processedClueIds());
        session.scannedClueIds.addAll(dto.scannedClueIds());
        session.points.set(Math.max(0, dto.points()));
        session.cluesFound.set(dto.cluesFound());
        session.updatedAt = dto.updatedAt();
        session.endedAt = dto.endedAt();
        try {
            session.status = SessionStatus.valueOf(dto.status());
        } catch (Exception ignored) {
            session.status = SessionStatus.RUNNING;
        }
        return session;
    }

	@Override
	public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> listSessionsByInvestigation(@NotNull UUID investigationId) {
		List<InvestigationProgressSessionDto> sessions = sessionsById.values().stream()
				.filter(session -> session.investigationId.equals(investigationId))
				.sorted(Comparator.comparingLong(session -> session.startedAt))
				.map(ProgressSession::snapshot)
				.toList();
		return CompletableFuture.completedFuture(List.copyOf(sessions));
	}

	@Override
	public @NotNull CompletableFuture<Collection<InvestigationProgressSessionDto>> loadProgress(@NotNull UUID playerId) {
		List<InvestigationProgressSessionDto> sessions = sessionsById.values().stream()
				.filter(s -> s.playerId.equals(playerId))
				.sorted(Comparator.comparingLong(s -> s.startedAt))
				.map(ProgressSession::snapshot)
				.toList();
		return CompletableFuture.completedFuture(List.copyOf(sessions));
	}


	@Override
	public @NotNull CompletableFuture<Boolean> addScannedClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			boolean added = session.addScannedClue(clueId);
			if (added) {
				persistAsync(session);
			}
			return CompletableFuture.completedFuture(added);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> hasScannedClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId) {
		try {
			ProgressSession session = findLatestSession(investigationId, playerId).orElse(null);
			boolean scanned = session != null && session.hasScannedClue(clueId);
			return CompletableFuture.completedFuture(scanned);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> hasScannedClue(@NotNull UUID sessionId, @NotNull UUID clueId) {
		try {
			ProgressSession session = requireSession(sessionId);
			return CompletableFuture.completedFuture(session.hasScannedClue(clueId));
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}
	private @NotNull ProgressSession getOrCreateSession(@NotNull UUID investigationId, @NotNull UUID playerId) {
		return getActiveSessionModel(investigationId, playerId)
				.orElseGet(() -> {
					Investigation<?, ?> investigation = requireInvestigation(investigationId);
					ProgressSession session = new ProgressSession(
							UUID.randomUUID(),
							investigationId,
							playerId,
							Math.max(0, investigation.getDetectiveProgress(playerId)),
							System.currentTimeMillis()
					);
					sessionsById.put(session.sessionId, session);
					activeSessionsByKey.put(new SessionKey(investigationId, playerId), session.sessionId);
					syncInvestigationProgress(investigationId, playerId, session.getPoints());
					// Same rule as startSession: sessions exist in the database from birth.
					persistAsync(session);
					return session;
				});
	}

	private @NotNull ProgressSession requireSession(@NotNull UUID sessionId) {
		ProgressSession session = sessionsById.get(sessionId);
		if (session == null) {
			throw new IllegalArgumentException("Session not found: " + sessionId);
		}
		return session;
	}

	private @NotNull Optional<ProgressSession> getActiveSessionModel(@NotNull UUID investigationId, @NotNull UUID playerId) {
		SessionKey key = new SessionKey(investigationId, playerId);
		UUID sessionId = activeSessionsByKey.get(key);
		if (sessionId == null) {
			return Optional.empty();
		}
		ProgressSession session = sessionsById.get(sessionId);
		if (session == null || !session.isActive()) {
			activeSessionsByKey.remove(key, sessionId);
			return Optional.empty();
		}
		return Optional.of(session);
	}

	private @NotNull Optional<ProgressSession> findLatestSession(@NotNull UUID investigationId, @NotNull UUID playerId) {
		Optional<ProgressSession> active = getActiveSessionModel(investigationId, playerId);
		if (active.isPresent()) {
			return active;
		}

		return sessionsById.values().stream()
				.filter(session -> session.investigationId.equals(investigationId) && session.playerId.equals(playerId))
				.max(Comparator.comparingLong(ProgressSession::getUpdatedAt));
	}

	private @NotNull Investigation<?, ?> requireInvestigation(@NotNull UUID investigationId) {
		Investigation<?, ?> investigation = pluginInvestigationManager().getInvestigation(investigationId);
		if (investigation == null) {
			throw new IllegalArgumentException("Investigation not found: " + investigationId);
		}
		return investigation;
	}

	private void syncInvestigationProgress(@NotNull UUID investigationId, @NotNull UUID playerId, int points) {
		try {
			Investigation<?, ?> investigation = pluginInvestigationManager().getInvestigation(investigationId);
			if (investigation != null) {
				investigation.setDetectiveProgress(playerId, Math.max(0, points));
			}
		} catch (Exception ignored) {
			// If the investigation manager is unavailable, keep the session state intact.
		}
	}

	private @NotNull InvestigationManager pluginInvestigationManager() {
		return Objects.requireNonNull(HomelandSecurity.getInstance(), "HomelandSecurity instance is not available").getInvestigationManager();
	}

	private record SessionKey(@NotNull UUID investigationId, @NotNull UUID playerId) {
        @Override
			public boolean equals(Object obj) {
				if (this == obj) {
					return true;
				}
				if (!(obj instanceof SessionKey(UUID id, UUID playerId1))) {
					return false;
				}
				return investigationId.equals(id) && playerId.equals(playerId1);
			}

	}

	private static final class ProgressSession {
		private final UUID sessionId;
		private final UUID investigationId;
		private final UUID playerId;
		private final long startedAt;
		private volatile long updatedAt;
		private volatile Long endedAt;
		private volatile SessionStatus status;
		private final AtomicInteger points;
		private final AtomicInteger cluesFound;
		/** Clues brushed out of the crime scene; these are what {@code cluesFound} counts. */
		private final Set<UUID> processedClueIds;
		/** Clues analyzed with the investigation scanner - a different act, tracked apart. */
		private final Set<UUID> scannedClueIds;

		private ProgressSession(
				@NotNull UUID sessionId,
				@NotNull UUID investigationId,
				@NotNull UUID playerId,
				int initialPoints,
				long timestamp
		) {
			this.sessionId = sessionId;
			this.investigationId = investigationId;
			this.playerId = playerId;
			this.startedAt = timestamp;
			this.updatedAt = timestamp;
			this.endedAt = null;
			this.status = SessionStatus.RUNNING;
			this.points = new AtomicInteger(Math.max(0, initialPoints));
			this.cluesFound = new AtomicInteger(0);
			this.processedClueIds = ConcurrentHashMap.newKeySet();
			this.scannedClueIds = ConcurrentHashMap.newKeySet();
		}

		private synchronized int getPoints() {
			return points.get();
		}

		private synchronized int getCluesFound() {
			return cluesFound.get();
		}

		private synchronized long getUpdatedAt() {
			return updatedAt;
		}

		private synchronized void touch() {
			this.updatedAt = System.currentTimeMillis();
		}

		private synchronized int setPoints(int points) {
			this.points.set(Math.max(0, points));
			touch();
			return this.points.get();
		}

		private synchronized int addPoints(int amount) {
			int next = Math.max(0, this.points.get() + amount);
			this.points.set(next);
			touch();
			return next;
		}

		private synchronized boolean hasProcessedClue(@NotNull UUID clueId) {
			return processedClueIds.contains(clueId);
		}

		private synchronized boolean hasScannedClue(@NotNull UUID clueId) {
			return scannedClueIds.contains(clueId);
		}

		/**
		 * Records a scanner analysis. Scanning is per session only (no cross-investigation dedupe
		 * set) and never touches {@code cluesFound}, which counts brushed clues.
		 */
		private synchronized boolean addScannedClue(@NotNull UUID clueId) {
			if (scannedClueIds.add(clueId)) {
				touch();
				return true;
			}
			return false;
		}

		private synchronized boolean addClue(@NotNull UUID clueId, @NotNull Set<UUID> globalProcessedClues) {
			if (!globalProcessedClues.add(clueId)) {
				return false;
			}
			if (processedClueIds.add(clueId)) {
				cluesFound.incrementAndGet();
				touch();
				return true;
			}
			return false;
		}

		private synchronized void close(@NotNull SessionStatus finalStatus) {
			this.status = Objects.requireNonNull(finalStatus, "finalStatus");
			this.endedAt = System.currentTimeMillis();
			touch();
		}

		private synchronized void restoreIfPossible() {
			if (status == SessionStatus.COMPLETED || status == SessionStatus.CANCELLED || status == SessionStatus.TIMED_OUT) {
				throw new IllegalStateException("Cannot restore a terminal session: " + sessionId + " (" + status + ")");
			}
			this.status = SessionStatus.RUNNING;
			this.endedAt = null;
			touch();
		}

		private synchronized boolean isActive() {
			return status == SessionStatus.CREATED || status == SessionStatus.RUNNING || status == SessionStatus.PAUSED;
		}

		@Contract(" -> new")
		private synchronized @NotNull InvestigationProgressSessionDto snapshot() {
			return new InvestigationProgressSessionDto(
					sessionId,
					investigationId,
					playerId,
					points.get(),
					cluesFound.get(),
					Set.copyOf(processedClueIds),
					Set.copyOf(scannedClueIds),
					status.name(),
					startedAt,
					updatedAt,
					endedAt
			);
		}
	}
}



