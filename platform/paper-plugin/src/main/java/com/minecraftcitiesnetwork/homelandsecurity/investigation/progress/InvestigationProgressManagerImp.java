package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import java.util.function.Supplier;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.util.SaveQueue;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationImp;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * In-memory implementation of {@link InvestigationProgressManager}.
 * <p>
 * The manager keeps a live session per investigation/player pair, mirrors point updates
 * back into the investigation detective progress, and deduplicates clue counting per
 * session.
 * <p>
 * A session is one detective's one claim, so each detective, and each new claim, can earn every
 * clue. Deduplicated across the whole case, a detective who claimed it again restarted at zero with
 * the clues they had already brushed worth nothing, and could end a full search on 99 of 100.
 */
public class InvestigationProgressManagerImp implements InvestigationProgressManager {

	private final @NotNull ConcurrentMap<UUID, ProgressSession> sessionsById = new ConcurrentHashMap<>();
	private final @NotNull ConcurrentMap<SessionKey, UUID> activeSessionsByKey = new ConcurrentHashMap<>();

	private final @NotNull SaveQueue<UUID> pendingSaves = new SaveQueue<>();

	private final @NotNull Logger logger;
	private final @NotNull Supplier<InvestigationManager> investigationManager;

	/**
	 * @param logger               where a failed save or delete is reported
	 * @param investigationManager asked each time, since it is built after this manager
	 */
	public InvestigationProgressManagerImp(@NotNull Logger logger, @NotNull Supplier<InvestigationManager> investigationManager) {
		this.logger = logger;
		this.investigationManager = investigationManager;
	}

	// Persistence repository (defaults to noop until database is ready)
	private @NotNull InvestigationProgressRepository progressRepository = new InvestigationProgressRepositoryNoop();

	/**
	 * Allows injecting a persistence repository implementation (MySQL) when the DB is initialized.
	 */
	public void setProgressRepository(@NotNull InvestigationProgressRepository repository) {
		this.progressRepository = repository;
	}

	@Override
	public @NotNull CompletableFuture<InvestigationProgressSessionDto> startSession(@NotNull UUID investigationId, @NotNull UUID playerId) {
		try {
			Optional<ProgressSession> existing = getActiveSessionModel(investigationId, playerId);
			if (existing.isPresent()) {
				return CompletableFuture.completedFuture(existing.orElseThrow().snapshot());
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
			persistCreated(session);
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
			int total = matchingSessions.stream().mapToInt(ProgressSession::points).sum();
			return CompletableFuture.completedFuture(total);
		}

		try {
			Optional<Investigation<?, ?>> found = pluginInvestigationManager().getInvestigation(investigationId);
			if (found.isEmpty()) {
				return CompletableFuture.completedFuture(0);
			}
			int total = found.orElseThrow().detectives().stream()
					.mapToInt(PoliceRole::progress)
					.sum();
			return CompletableFuture.completedFuture(total);
		} catch (Exception ignored) {
			return CompletableFuture.completedFuture(0);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> getPoints(@NotNull UUID investigationId, @NotNull UUID playerId) {
		Optional<ProgressSession> session = findLatestSession(investigationId, playerId);
		if (session.isPresent()) {
			return CompletableFuture.completedFuture(session.orElseThrow().points());
		}

		int fallback = 0;
		try {
			Optional<Investigation<?, ?>> investigation = pluginInvestigationManager().getInvestigation(investigationId);
			if (investigation.isPresent()) {
				fallback = investigation.orElseThrow().getDetectiveProgress(playerId);
			}
		} catch (Exception ignored) {
			// Fallback remains 0 when the investigation manager is unavailable.
		}
		return CompletableFuture.completedFuture(fallback);
	}

	@Override
	public @NotNull CompletableFuture<Integer> getClues(@NotNull UUID investigationId) {
		long clues = sessionsById.values().stream()
				.filter(session -> session.investigationId.equals(investigationId))
				.flatMap(session -> session.processedClueIds.stream())
				.distinct()
				.count();
		return CompletableFuture.completedFuture((int) clues);
	}

	@Override
	public @NotNull CompletableFuture<Integer> getClues(@NotNull UUID investigationId, @NotNull UUID playerId) {
		return CompletableFuture.completedFuture(
				findLatestSession(investigationId, playerId).map(ProgressSession::cluesFound).orElse(0));
	}

	@Override
	public @NotNull CompletableFuture<Integer> setPoints(@NotNull UUID investigationId, @NotNull UUID playerId, int points) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			int sanitized = Math.max(0, points);
			session.setPoints(sanitized);
			syncInvestigationProgress(investigationId, playerId, sanitized);
			persist(session);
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
			persist(session, awardRows(1, amount), reason);
			return CompletableFuture.completedFuture(newPoints);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> addClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			boolean added = session.addClue(clueId);
			if (added) {
				persist(session);
			}
			return CompletableFuture.completedFuture(added);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> addClues(
			@NotNull UUID investigationId,
			@NotNull UUID playerId,
			@NotNull Set<UUID> clueIds,
			int pointsEach,
			@NotNull String reason
	) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			int added = session.addClues(clueIds);
			if (added == 0) {
				return CompletableFuture.completedFuture(session.points());
			}
			int newPoints = session.addPoints(added * pointsEach);
			syncInvestigationProgress(investigationId, playerId, newPoints);
			persist(session, awardRows(added, pointsEach), reason);
			return CompletableFuture.completedFuture(newPoints);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Integer> takeBackClues(
			@NotNull UUID investigationId,
			@NotNull UUID playerId,
			@NotNull Set<UUID> clueIds,
			int pointsEach,
			@NotNull String reason
	) {
		try {
			Optional<ProgressSession> open = getActiveSessionModel(investigationId, playerId);
			int paid = open.map(session -> session.removeClues(clueIds)).orElse(0);
			if (paid > 0) {
				ProgressSession session = open.orElseThrow();
				syncInvestigationProgress(investigationId, playerId, session.addPoints(-paid * pointsEach));
				persist(session, awardRows(paid, -pointsEach), reason);
			}
			// An earlier claim's session holds what it brushed too, and the search reads every one.
			List<ProgressSession> earlier = sessionsById.values().stream()
					.filter(session -> session.investigationId.equals(investigationId) && session.playerId.equals(playerId))
					.filter(session -> open.map(found -> found != session).orElse(true))
					.toList();
			for (ProgressSession session : earlier) {
				if (session.removeClues(clueIds) > 0) {
					persist(session);
				}
			}
			return CompletableFuture.completedFuture(paid);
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
			persist(session, awardRows(1, amount), reason);
			return CompletableFuture.completedFuture(newPoints);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> addClue(@NotNull UUID sessionId, @NotNull UUID clueId) {
		try {
			ProgressSession session = requireSession(sessionId);
			boolean added = session.addClue(clueId);
			if (added) {
				persist(session);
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
			return persist(session);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	/**
	 * The award rows of {@code count} awards of {@code each} points: none when they pay nothing, so a
	 * row says why points moved. The award trail is the only place the reason for each award is
	 * kept; the session row stores only totals.
	 */
	private static @NotNull List<Integer> awardRows(int count, int each) {
		return each == 0 ? List.of() : Collections.nCopies(count, each);
	}

	/** Stores a session just made: the one save that writes a row that is not there yet. */
	private void persistCreated(@NotNull ProgressSession session) {
		queueSave(session, snapshot -> progressRepository.saveSession(snapshot), "Failed to store new progress session ");
	}

	/** Saves a session already stored, logging nothing. */
	private @NotNull CompletableFuture<Void> persist(@NotNull ProgressSession session) {
		return persist(session, List.of(), "");
	}

	/**
	 * Saves a session already stored, with an award row for each of {@code awards}, only while its
	 * row is still there. A save waits for the one before it of the same session, so it can be asked
	 * of the writer after the case's progress was deleted - a timeout that sends the case cold, a
	 * case voided - and must not bring the session back.
	 */
	private @NotNull CompletableFuture<Void> persist(
			@NotNull ProgressSession session, @NotNull List<Integer> awards, @NotNull String reason) {
		return queueSave(session, snapshot -> progressRepository.saveSessionIfStored(snapshot, awards, reason),
				"Failed to save progress session ");
	}

	/**
	 * Queues a save of the session behind its earlier ones, so two saves of it never pass each other.
	 * The session is read when its save is asked of the writer, not before, so the save writes it as
	 * it is then.
	 *
	 * @return the save, which completes once it is written or has failed and been logged
	 */
	private @NotNull CompletableFuture<Void> queueSave(
			@NotNull ProgressSession session,
			@NotNull Function<InvestigationProgressSessionDto, CompletableFuture<?>> save,
			@NotNull String failure
	) {
		UUID sessionId = session.sessionId;
		return pendingSaves.queue(sessionId, () -> save.apply(session.snapshot()).<Void>thenApply(_ -> null))
				.exceptionally(ex -> {
					StyledLog.warn(logger, "Progress", failure + sessionId, ex);
					return null;
				});
	}

	/**
	 * Every save asked for so far, done once each has been written or has failed and been logged.
	 * Shutdown waits on it before the database closes: a save queued behind another of its session
	 * reaches the writer only when that one ends, and by then the writer may have stopped taking
	 * writes.
	 */
	public @NotNull CompletableFuture<Void> queuedSaves() {
		return pendingSaves.all();
	}

	/** Whether a save of the session is still queued or running. */
	boolean hasQueuedSave(@NotNull UUID sessionId) {
		return pendingSaves.isQueued(sessionId);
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

	/**
	 * Restores the sessions of every one of these cases, read in one go. Boot restores every open
	 * case, and one read per case there meant thousands of them.
	 */
	@Override
	public @NotNull CompletableFuture<Void> restoreSessionsForInvestigations(@NotNull Collection<UUID> investigationIds) {
		try {
			return progressRepository.listActiveByInvestigations(investigationIds).thenAccept(this::rehydrateActive);
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	private void rehydrateActive(@NotNull Collection<InvestigationProgressSessionDto> persistedSessions) {
		for (InvestigationProgressSessionDto dto : persistedSessions) {
			ProgressSession session = createSessionFromDto(dto);

			// Terminal sessions are history: rehydrating one would hand a demoted or solved case
			// back its old clock, and the inactivity sweep would immediately demote it again.
			if (!session.isActive()) {
				continue;
			}

			rehydrate(session);
		}
	}

	/**
	 * Places a session back into the in-memory indexes and mirrors its points onto the investigation.
	 * The session carries its own processed clues, so a clue it already paid for still pays nothing
	 * after a restart.
	 */
	private void rehydrate(@NotNull ProgressSession session) {
		sessionsById.put(session.sessionId, session);
		activeSessionsByKey.put(new SessionKey(session.investigationId, session.playerId), session.sessionId);
		// Restored, not awarded: the points are already stored in the session, and a save per
		// restored session re-sent every case the boot restores.
		try {
			Optional<Investigation<?, ?>> found = pluginInvestigationManager().getInvestigation(session.investigationId);
			if (found.isPresent() && found.orElseThrow() instanceof InvestigationImp<?, ?> investigation) {
				investigation.restoreDetectiveProgress(session.playerId, Math.max(0, session.points()));
			}
		} catch (Exception ignored) {
			// If the investigation manager is unavailable, keep the session state intact.
		}
	}

	@Override
	public @NotNull CompletableFuture<Void> closeSession(@NotNull UUID sessionId, @NotNull SessionStatus finalStatus) {
		try {
			ProgressSession session = requireSession(sessionId);
			session.close(finalStatus);
			activeSessionsByKey.remove(new SessionKey(session.investigationId, session.playerId), session.sessionId);
			// Queued behind the session's other saves, so none of them writes over the closure.
			return persist(session);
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
			}
			// Delete from persistence as well
			return progressRepository.deleteSession(sessionId).exceptionally(ex -> {
				StyledLog.warn(logger, "Progress",
						"Failed to delete persisted session " + sessionId, ex);
				return null;
			});
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Void> deleteAllProgressForInvestigation(@NotNull UUID investigationId) {
		try {
			// Remove all session entries for the investigation. A save still queued writes only a stored
			// session, so none brings one back after the delete.
			sessionsById.values().removeIf(session -> session.investigationId.equals(investigationId));
			// Remove any active session keys for this investigation
			activeSessionsByKey.keySet().removeIf(key -> key.investigationId.equals(investigationId));
			// Delete persisted rows
			return progressRepository.deleteByInvestigation(investigationId).exceptionally(ex -> {
				StyledLog.warn(logger, "Progress",
						"Failed to delete persisted sessions for investigation " + investigationId, ex);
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
        session.endedAt = dto.endedAt().isPresent() ? Long.valueOf(dto.endedAt().getAsLong()) : null;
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
	public @NotNull CompletableFuture<OptionalInt> addScannedClue(
			@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId, int points, @NotNull String reason) {
		try {
			ProgressSession session = getOrCreateSession(investigationId, playerId);
			if (!session.addScannedClue(clueId)) {
				return CompletableFuture.completedFuture(OptionalInt.empty());
			}
			int newPoints = session.addPoints(points);
			syncInvestigationProgress(investigationId, playerId, newPoints);
			persist(session, awardRows(1, points), reason);
			return CompletableFuture.completedFuture(OptionalInt.of(newPoints));
		} catch (Exception exception) {
			return CompletableFuture.failedFuture(exception);
		}
	}

	@Override
	public @NotNull CompletableFuture<Boolean> hasScannedClue(@NotNull UUID investigationId, @NotNull UUID playerId, @NotNull UUID clueId) {
		try {
			boolean scanned = findLatestSession(investigationId, playerId)
					.map(session -> session.hasScannedClue(clueId))
					.orElse(false);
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
					syncInvestigationProgress(investigationId, playerId, session.points());
					// Same rule as startSession: sessions exist in the database from birth.
					persistCreated(session);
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
				.max(Comparator.comparingLong(ProgressSession::updatedAt));
	}

	private @NotNull Investigation<?, ?> requireInvestigation(@NotNull UUID investigationId) {
		Optional<Investigation<?, ?>> investigation = pluginInvestigationManager().getInvestigation(investigationId);
		if (investigation.isEmpty()) {
			throw new IllegalArgumentException("Investigation not found: " + investigationId);
		}
		return investigation.orElseThrow();
	}

	private void syncInvestigationProgress(@NotNull UUID investigationId, @NotNull UUID playerId, int points) {
		try {
			Optional<Investigation<?, ?>> investigation = pluginInvestigationManager().getInvestigation(investigationId);
			if (investigation.isPresent()) {
				investigation.orElseThrow().setDetectiveProgress(playerId, Math.max(0, points));
			}
		} catch (Exception ignored) {
			// If the investigation manager is unavailable, keep the session state intact.
		}
	}

	private @NotNull InvestigationManager pluginInvestigationManager() {
		return investigationManager.get();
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
		private final @NotNull UUID sessionId;
		private final @NotNull UUID investigationId;
		private final @NotNull UUID playerId;
		private final long startedAt;
		private volatile long updatedAt;
		private volatile @Nullable Long endedAt;
		private volatile @NotNull SessionStatus status;
		private final @NotNull AtomicInteger points;
		private final @NotNull AtomicInteger cluesFound;
		/** Clues brushed out of the crime scene; these are what {@code cluesFound} counts. */
		private final @NotNull Set<UUID> processedClueIds;
		/** Clues analyzed with the investigation scanner - a different act, tracked apart. */
		private final @NotNull Set<UUID> scannedClueIds;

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

		private synchronized int points() {
			return points.get();
		}

		private synchronized int cluesFound() {
			return cluesFound.get();
		}

		private synchronized long updatedAt() {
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

		private synchronized boolean hasScannedClue(@NotNull UUID clueId) {
			return scannedClueIds.contains(clueId);
		}

		/**
		 * Records a scanner analysis. Never touches {@code cluesFound}, which counts brushed clues.
		 */
		private synchronized boolean addScannedClue(@NotNull UUID clueId) {
			if (scannedClueIds.add(clueId)) {
				touch();
				return true;
			}
			return false;
		}

		private synchronized boolean addClue(@NotNull UUID clueId) {
			if (processedClueIds.add(clueId)) {
				cluesFound.incrementAndGet();
				touch();
				return true;
			}
			return false;
		}

		/** Counts each of these clues not counted yet, and says how many that was. */
		private synchronized int addClues(@NotNull Set<UUID> clueIds) {
			int added = (int) clueIds.stream().filter(processedClueIds::add).count();
			if (added > 0) {
				cluesFound.addAndGet(added);
				touch();
			}
			return added;
		}

		/** Forgets each of these clues it counted, and says how many that was. */
		private synchronized int removeClues(@NotNull Set<UUID> clueIds) {
			int removed = (int) clueIds.stream().filter(processedClueIds::remove).count();
			if (removed > 0) {
				cluesFound.addAndGet(-removed);
				touch();
			}
			return removed;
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
			Long ended = endedAt;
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
					ended == null ? OptionalLong.empty() : OptionalLong.of(ended)
			);
		}
	}
}

