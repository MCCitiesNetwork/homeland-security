package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerRecapturedEvent;
import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.FugitiveManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailResult;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingEntry;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.data.record.JailHistoryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.JailHistoryRow;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * Implementation of {@link JailingManager} that uses {@link PoliceRegionManager}
 * to find jail regions and teleport players to them.
 * <p>
 * Sentences follow a <em>time served</em> model: the player's most recent {@code JAIL} history row
 * doubles as their active sentence, and its working columns ({@code remaining_ms},
 * {@code checkpoint_at_epoch_ms}, {@code serving}) are advanced only while the player is online and
 * not a fugitive. A repeating serving task advances online prisoners, detects expiry and
 * periodically autosaves; reads advance the clock too, so remaining time is exact at any instant.
 */
public final class JailingManagerImp implements JailingManager {

    private static final String EXPIRY_ACTOR = "system:expiry";

    /**
     * What a sentence that ran out is released for, however the last of it went: waiting it out in
     * a cell, or working it off in the mine. The two are the same event to the prisoner - their
     * time is up - and the same line belongs on the record either way.
     */
    private static final String SERVED_REASON = "Sentence served";

    /** Fallback timings for the unlikely case the jailing config failed to load. */
    private static final long FALLBACK_TASK_INTERVAL_MS = 1_000L;
    private static final long FALLBACK_AUTOSAVE_INTERVAL_MS = 60_000L;

    /** Keeps the unloaded-release-world complaint to once per server session. */
    private final AtomicBoolean warnedAboutMissingReleaseWorld = new AtomicBoolean();

    private final PoliceRegionManager policeRegionManager;
    private final RegionService regionService;
    private final @NotNull HomelandDatabase database;
    private final HomelandSecurity plugin;
    private final @NotNull EventPublisher events;
    private final @NotNull List<JailHistoryDto> jailHistoryDtos;
    private final @NotNull PlayerRecordManager recordManager;

    private final @NotNull FugitiveManagerImp fugitiveManager;

    /** Holds what each jailing took off its prisoner, filed under that jailing. */
    private final @NotNull JailInventoryVault inventoryVault;

    /**
     * The active sentence per player: their latest {@code JAIL} row, as it is being served.
     */
    private final Map<UUID, ActiveSentence> activeSentences = new ConcurrentHashMap<>();

    private @Nullable BukkitRunnable servingTask;
    private long lastAutosaveAt;

    public JailingManagerImp(
            @NotNull PoliceRegionManager policeRegionManager,
            @NotNull RegionService regionService,
            @NotNull HomelandDatabase database,
            @NotNull HomelandSecurity plugin,
            @NotNull EventPublisher events
    ) {
        this.policeRegionManager = Objects.requireNonNull(policeRegionManager, "policeRegionManager");
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.database = Objects.requireNonNull(database, "database");
        this.plugin = plugin;
        this.events = Objects.requireNonNull(events, "events");
        this.jailHistoryDtos = new CopyOnWriteArrayList<>();
        this.recordManager = plugin.getPlayerRecordManager();
        this.fugitiveManager = new FugitiveManagerImp(this, plugin, events);
        this.inventoryVault = new JailInventoryVault(plugin, database);
    }

    /**
     * The property room holding what jailings have taken off their prisoners.
     * <p>
     * Internal on purpose: belongings move on the events the manager already owns - a jailing, a
     * release - and the only outside caller is the join listener, settling what an offline prisoner
     * postponed.
     */
    public @NotNull JailInventoryVault getInventoryVault() {
        return inventoryVault;
    }


    @Override
    public void load() {
            // On a reload there may be live sentences in memory that advanced past the last autosave;
            // flush them first so reading the DB back does not rewind served time.
            CompletableFuture<Void> flushed = activeSentences.isEmpty()
                    ? CompletableFuture.completedFuture(null)
                    : saveAllSentences();

            flushed
                    .thenCompose(_ -> database.query(JailHistoryMapper.class, JailHistoryMapper::selectAll))
                    .thenAccept(jailHistoryRows -> {
                        jailHistoryDtos.clear(); // clean for re-loading
                        activeSentences.clear();
                        for (JailHistoryRow jailHistoryRow : jailHistoryRows) {
                            jailHistoryDtos.add(JailHistoryDto.loadEntry(jailHistoryRow));
                        }
                        restoreActiveSentences(jailHistoryRows);
                        StyledLog.info(plugin.getComponentLogger(), Component.text()
                                .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                                .append(Component.text("Preloaded ", NamedTextColor.GRAY))
                                .append(Component.text(jailHistoryDtos.size(), NamedTextColor.GREEN))
                                .append(Component.text(" jail history entries, ", NamedTextColor.GRAY))
                                .append(Component.text(activeSentences.size(), NamedTextColor.GREEN))
                                .append(Component.text(" active sentence(s).", NamedTextColor.GRAY))
                                .build());
                        startServingTask();
                        resumeOnlineSentences();
                    }).exceptionally(ex -> {
                        StyledLog.error(plugin.getComponentLogger(), "Jail", "Failed to preload jail history data: " + ex.getMessage());
                        return null;
                    });
    }

    /**
     * Resumes the clock for prisoners that are already online when sentences are (re)loaded.
     * <p>
     * {@link #restoreActiveSentences} always restores rows paused, and the join listener is the only
     * other resume point — without this, a config reload (or a boot with players already online)
     * would freeze every online prisoner's sentence until they relog. Mirrors the join flow:
     * the resume decision waits for the persisted fugitive flag, and fugitives stay paused.
     */
    public void resumeOnlineSentences() {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (UUID playerId : activeSentences.keySet()) {
                Player online = plugin.getServer().getPlayer(playerId);
                if (online == null || !online.isOnline()) {
                    continue;
                }

                fugitiveManager.restoreFugitive(online)
                        .thenAccept(isFugitive -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (!isFugitive && online.isOnline()) {
                                resumeSentence(playerId);
                            }
                        }))
                        .exceptionally(ex -> {
                            StyledLog.warn(plugin.getComponentLogger(), jailLog("Failed to resume sentence of online prisoner "
                                    + online.getName() + ": " + ex.getMessage(), NamedTextColor.RED));
                            return null;
                        });
            }
        });
    }

    /**
     * Rebuilds the active-sentence map: for each player, their latest {@code JAIL} row, if no
     * {@code RELEASE} has closed it and it still owes time.
     * <p>
     * Read this way round rather than off the latest row of any type, because a row that is not a
     * jailing must not be able to hide one that is - a {@code RECAPTURE} is filed against a
     * sentence that is still running, and taking it as the latest word would free the prisoner it
     * belongs to at the next restart.
     * <p>
     * Rows persisted as serving restore <em>paused</em>: the downtime between shutdown and now was
     * not served, and the sentence resumes when the player joins.
     */
    private void restoreActiveSentences(@NotNull Collection<JailHistoryRow> jailHistoryRows) {
        Map<UUID, JailHistoryRow> latestJailByPlayer = new HashMap<>();
        Map<UUID, Long> lastReleasedAtByPlayer = new HashMap<>();

        for (JailHistoryRow row : jailHistoryRows) {
            UUID playerUniqueIdentifier = row.criminalUniqueIdentifier();
            if (JailHistoryDto.JailHistoryType.JAIL.getId().equals(row.eventType())) {
                latestJailByPlayer.merge(playerUniqueIdentifier, row,
                        (a, b) -> a.eventAtEpochMs() >= b.eventAtEpochMs() ? a : b);
            } else if (JailHistoryDto.JailHistoryType.RELEASE.getId().equals(row.eventType())) {
                lastReleasedAtByPlayer.merge(playerUniqueIdentifier, row.eventAtEpochMs(), Math::max);
            }
        }

        for (Map.Entry<UUID, JailHistoryRow> jailing : latestJailByPlayer.entrySet()) {
            JailHistoryRow latest = jailing.getValue();
            long lastReleasedAt = lastReleasedAtByPlayer.getOrDefault(jailing.getKey(), Long.MIN_VALUE);

            boolean stillOwed = lastReleasedAt < latest.eventAtEpochMs()
                    && latest.remainingMs() != null
                    && latest.remainingMs() > 0;

            if (!stillOwed) {
                continue;
            }

            // Restored paused, and with no release reason, which a JAIL row is never written with.
            JailHistoryRow paused = new JailHistoryRow(
                    latest.changeUuid(),
                    latest.criminalUniqueIdentifier(),
                    latest.eventType(),
                    latest.eventAtEpochMs(),
                    latest.actorIdentifier(),
                    latest.reason(),
                    latest.jailRegionIdentifier(),
                    latest.sentenceLengthMs(),
                    null,
                    latest.metadata(),
                    latest.remainingMs(),
                    latest.checkpointAtEpochMs(),
                    false);

            activeSentences.put(latest.criminalUniqueIdentifier(), new ActiveSentence(paused));
        }
    }

    /**
     * Starts the repeating serving task: advances online serving prisoners by measured wall-clock
     * delta, releases expired sentences, and autosaves periodically to bound crash loss.
     */
    private void startServingTask() {
        if (servingTask != null) {
            return;
        }

        long ticks = Math.max(1L, taskIntervalMillis() / 50L);
        lastAutosaveAt = System.currentTimeMillis();

        servingTask = new BukkitRunnable() {
            @Override
            public void run() {
                tickSentences();
            }
        };
        servingTask.runTaskTimer(plugin, ticks, ticks);
    }

    private void tickSentences() {
        List<UUID> expired = new ArrayList<>();

        for (Map.Entry<UUID, ActiveSentence> entry : activeSentences.entrySet()) {
            ActiveSentence row = entry.getValue();
            if (!Boolean.TRUE.equals(row.getServing())) {
                continue;
            }

            advance(row);
            if (row.getRemainingMs() != null && row.getRemainingMs() <= 0) {
                expired.add(entry.getKey());
            }
        }

        for (UUID playerId : expired) {
            releaseSentence(playerId, EXPIRY_ACTOR, SERVED_REASON);
        }

        long now = System.currentTimeMillis();
        if (now - lastAutosaveAt >= autosaveIntervalMillis()) {
            lastAutosaveAt = now;
            saveSentenceRows(activeSentences.values().stream()
                    .filter(row -> Boolean.TRUE.equals(row.getServing()))
                    .toList());
        }
    }

    /**
     * Materializes elapsed serving time into the row: {@code remaining -= now - checkpoint}.
     * No-op while paused, and always driven by measured wall clock, never an assumed period.
     */
    private void advance(@NotNull ActiveSentence row) {
        if (!Boolean.TRUE.equals(row.getServing())) {
            return;
        }

        long now = System.currentTimeMillis();
        long remaining = row.getRemainingMs() == null ? 0L : row.getRemainingMs();
        long delta = row.getCheckpointAtEpochMs() == null ? 0L : Math.max(0L, now - row.getCheckpointAtEpochMs());

        row.setRemainingMs(Math.max(0L, remaining - delta));
        row.setCheckpointAtEpochMs(now);
    }

    private @NotNull CompletableFuture<Void> saveSentenceRow(@NotNull ActiveSentence row) {
        JailHistoryRow snapshot = row.toRow();
        return database.update(JailHistoryMapper.class, mapper -> mapper.upsert(snapshot))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to save sentence row for "
                            + row.getCriminalUniqueIdentifier() + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    /**
     * Writes these sentence rows whole, as one batch. Whole rather than only the working columns:
     * this is also what retries a first write that failed, and a row amended since.
     */
    private @NotNull CompletableFuture<Void> saveSentenceRows(@NotNull Collection<ActiveSentence> rows) {
        if (rows.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<JailHistoryRow> snapshots = rows.stream().map(ActiveSentence::toRow).toList();
        return database.batch(JailHistoryMapper.class, mapper -> snapshots.forEach(mapper::upsert))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to save the sentence rows of "
                            + snapshots.stream().map(row -> row.criminalUniqueIdentifier().toString())
                                    .collect(Collectors.joining(", "))
                            + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    /**
     * Builds a jail-prefixed log line.
     */
    private static @NotNull Component jailLog(@NotNull String message, @NotNull NamedTextColor color) {
        return Component.text()
                .append(Component.text("[Jail] ", NamedTextColor.GOLD))
                .append(Component.text(message, color))
                .build();
    }

    @Override
    public @NotNull Optional<JailHistoryRow> getActiveSentence(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(activeSentences.get(playerUniqueIdentifier)).map(ActiveSentence::toRow);
    }

    @Override
    public @NotNull OptionalLong getRemainingSentenceMs(@NotNull UUID playerUniqueIdentifier) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null) {
            return OptionalLong.empty();
        }
        advance(row);
        return OptionalLong.of(row.getRemainingMs() == null ? 0L : row.getRemainingMs());
    }

    @Override
    public @NotNull CompletableFuture<Void> reduceSentence(@NotNull UUID playerUniqueIdentifier, long creditMs, @NotNull String reason) {
        return adjustSentence(playerUniqueIdentifier, SentenceAdjustment.REDUCE, creditMs, "system:reduction", reason);
    }

    @Override
    public @NotNull CompletableFuture<Void> adjustSentence(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull SentenceAdjustment adjustment,
            long amountMs,
            @NotNull String actorIdentifier,
            @NotNull String reason
    ) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || amountMs < 0) {
            return CompletableFuture.completedFuture(null);
        }

        // A zero amount is only meaningful as SET: setting a sentence to nothing releases, while
        // adding or subtracting nothing is a no-op that would still write a row for no reason.
        if (amountMs == 0 && adjustment != SentenceAdjustment.SET) {
            return CompletableFuture.completedFuture(null);
        }

        advance(row);
        long remaining = row.getRemainingMs() == null ? 0L : row.getRemainingMs();

        long updated = switch (adjustment) {
            case ADD -> remaining + amountMs;
            case REDUCE -> Math.max(0L, remaining - amountMs);
            case SET -> amountMs;
        };
        row.setRemainingMs(updated);

        StyledLog.info(plugin.getComponentLogger(), jailLog("Sentence of " + playerUniqueIdentifier + " adjusted ("
                + adjustment + " " + amountMs + " ms by " + actorIdentifier + ": " + reason + "), "
                + updated + " ms remaining.", NamedTextColor.GRAY));

        if (updated <= 0) {
            // The adjustment's reason describes the credit, not the release. A jail-mine credit
            // names the ore that paid for it, and "released for: DIAMOND_ORE" is nonsense on a
            // record - the prisoner's time ran out, which is the same thing that happens when a
            // clock reaches zero on its own. A SET to nothing is the exception: that is somebody
            // deliberately letting them out early, and why they did it is the whole point of it.
            String releaseReason = adjustment == SentenceAdjustment.SET ? reason : SERVED_REASON;
            return releaseSentence(playerUniqueIdentifier, actorIdentifier, releaseReason);
        }
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> pauseSentence(@NotNull UUID playerUniqueIdentifier) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || !Boolean.TRUE.equals(row.getServing())) {
            return CompletableFuture.completedFuture(null);
        }

        advance(row);
        row.setServing(false);
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> resumeSentence(@NotNull UUID playerUniqueIdentifier) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || Boolean.TRUE.equals(row.getServing())) {
            return CompletableFuture.completedFuture(null);
        }

        row.setServing(true);
        row.setCheckpointAtEpochMs(System.currentTimeMillis());
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> releaseSentence(@NotNull UUID playerUniqueIdentifier, @NotNull String actorIdentifier, @NotNull String reason) {
        ActiveSentence row = activeSentences.remove(playerUniqueIdentifier);
        if (row == null) {
            return CompletableFuture.completedFuture(null);
        }

        advance(row);
        row.setRemainingMs(0L);
        row.setServing(false);
        row.setCheckpointAtEpochMs(System.currentTimeMillis());

        // Freed means no longer a fugitive, whoever freed them and wherever they are: with no
        // active sentence there is nothing to recapture them into, and the sticky flag would
        // otherwise survive forever. Works offline; the at-large time ledger is preserved.
        this.fugitiveManager.clearFugitive(playerUniqueIdentifier)
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to clear fugitive status of released "
                            + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });

        applyJailedGroups(playerUniqueIdentifier, false);

        // Whatever the property room holds for them. Offline, it waits for their next login.
        inventoryVault.release(playerUniqueIdentifier);

        CompletableFuture<Void> rowSaved = saveSentenceRow(row);

        String jailRegionIdentifier = row.getJailRegionIdentifier() != null ? row.getJailRegionIdentifier() : "unknown";
        long sentenceLengthMs = row.getSentenceLengthMs() != null ? row.getSentenceLengthMs() : 0L;

        // Record + event work happens on the main thread: recordRelease fires PlayerReleasedEvent.
        plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(playerUniqueIdentifier)
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    var releaseDto = criminalRecord.recordRelease(
                            actorIdentifier,
                            reason,
                            jailRegionIdentifier,
                            sentenceLengthMs,
                            null,
                            Bukkit.getOfflinePlayer(playerUniqueIdentifier)
                    );

                    jailHistoryDtos.add(releaseDto);

                    saveHistoryRow(releaseDto, "the release of " + playerUniqueIdentifier);

                    // The wanted level is deliberately not touched here: it already cleared the
                    // moment they were jailed, and anything filed since - like the escape charge
                    // of a fugitive - stays owed after the sentence ends.
                    plugin.getJailNotificationService().notifyReleased(playerUniqueIdentifier, jailRegionIdentifier, reason);
                    teleportToReleasePoint(Bukkit.getPlayer(playerUniqueIdentifier));
                    StyledLog.info(plugin.getComponentLogger(), jailLog("Released " + playerUniqueIdentifier + " (" + actorIdentifier + ": " + reason + ")", NamedTextColor.GREEN));
                }))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to record release of " + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });

        return rowSaved;
    }

    /**
     * A jailing amended after its case was deleted.
     *
     * @param jailing  the amended event
     * @param released whether the time taken off ended a sentence that was still running
     */
    public record AmendedJailing(@NotNull JailHistoryDto jailing, boolean released) {
    }

    /**
     * Deletes jail events of a deleted case, as if they had never happened.
     * <p>
     * No release row, no event, no message. A sentence among them that is still running ends
     * quietly - groups off, belongings handed back, out through the release point - because a
     * release announced for a crime that officially never happened would be the crime announcing
     * itself. The record's own copy is the caller's to erase. Must be called on the main thread.
     *
     * @param playerUniqueIdentifier whose events these are
     * @param changeUuids            the events to delete
     * @return true when a running sentence among them was ended
     */
    public boolean eraseJailEntries(@NotNull UUID playerUniqueIdentifier, @NotNull Set<UUID> changeUuids) {
        if (changeUuids.isEmpty()) {
            return false;
        }

        ActiveSentence active = activeSentences.get(playerUniqueIdentifier);
        boolean released = active != null && changeUuids.contains(active.getChangeUuid());
        if (released) {
            endSentenceQuietly(playerUniqueIdentifier);
        }

        jailHistoryDtos.removeIf(dto -> changeUuids.contains(dto.changeUuid()));
        deleteHistoryRows(changeUuids);

        // Second pass: an autosave of the sentence row already on its way when it was taken out of
        // the active map can land after the delete and write it back. Finding nothing is normal.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> deleteHistoryRows(changeUuids), 100L);
        return released;
    }

    /**
     * Amends a jailing that stays after its case was deleted, because it also answered for other
     * charges: the case's reasons out of its reason, and the case's time off its sentence.
     * <p>
     * Quiet, like {@link #eraseJailEntries}. When the sentence is still running and what is taken
     * off leaves nothing, it ends the same quiet way. Must be called on the main thread.
     *
     * @param playerUniqueIdentifier whose jailing this is
     * @param jailChangeUuid         the jailing
     * @param reason                 its new reason, or null to leave it as it is
     * @param minutesToRemove        minutes to take off its sentence
     * @return the amended jailing, or empty when there is no such jailing
     */
    public @NotNull Optional<AmendedJailing> amendJailing(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull UUID jailChangeUuid,
            @Nullable String reason,
            long minutesToRemove
    ) {
        JailHistoryDto current = jailHistoryDtos.stream()
                .filter(dto -> dto.changeUuid().equals(jailChangeUuid))
                .findFirst()
                .orElse(null);
        if (current == null) {
            return Optional.empty();
        }

        long removeMs = TimeUnit.MINUTES.toMillis(Math.max(0L, minutesToRemove));
        String newReason = reason != null ? reason : current.reason();
        Long sentenceLengthMs = current.sentenceLengthMs() == null
                ? null
                : Math.max(0L, current.sentenceLengthMs() - removeMs);

        // A jailing that is not the running sentence has ended, so its working columns are settled:
        // nothing left, not serving. Writing back whatever the in-memory copy last held would store
        // a released jailing as still owing time.
        Long remainingMs = 0L;
        Long checkpointAtEpochMs = current.checkpointAtEpochMs();
        Boolean serving = false;
        boolean released = false;

        ActiveSentence active = activeSentences.get(playerUniqueIdentifier);
        if (active != null && active.getChangeUuid().equals(jailChangeUuid)) {
            advance(active);
            long left = Math.max(0L, (active.getRemainingMs() == null ? 0L : active.getRemainingMs()) - removeMs);
            active.setReason(newReason);
            active.setSentenceLengthMs(sentenceLengthMs);
            active.setRemainingMs(left);

            remainingMs = left;
            checkpointAtEpochMs = active.getCheckpointAtEpochMs();
            serving = active.getServing();

            if (left <= 0L) {
                endSentenceQuietly(playerUniqueIdentifier);
                serving = false;
                released = true;
            }
        }

        JailHistoryDto amended = new JailHistoryDtoImp(
                current.changeUuid(),
                current.criminalUniqueIdentifier(),
                current.eventType(),
                current.eventAtEpochMs(),
                current.actorIdentifier(),
                newReason,
                current.jailRegionIdentifier(),
                sentenceLengthMs,
                current.metadata(),
                remainingMs,
                checkpointAtEpochMs,
                serving
        );

        jailHistoryDtos.replaceAll(dto -> dto.changeUuid().equals(jailChangeUuid) ? amended : dto);
        saveHistoryRow(amended, "the amended jailing " + jailChangeUuid);
        return Optional.of(new AmendedJailing(amended, released));
    }

    /**
     * Ends a sentence the way {@link #releaseSentence} does - fugitive flag cleared, groups off,
     * belongings handed back, out through the release point - but files, announces and tells
     * nobody anything, because the sentence is being erased rather than served.
     */
    private void endSentenceQuietly(@NotNull UUID playerUniqueIdentifier) {
        if (activeSentences.remove(playerUniqueIdentifier) == null) {
            return;
        }

        this.fugitiveManager.clearFugitive(playerUniqueIdentifier)
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to clear fugitive status of "
                            + playerUniqueIdentifier + " while erasing their sentence: " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
        applyJailedGroups(playerUniqueIdentifier, false);
        inventoryVault.release(playerUniqueIdentifier);
        teleportToReleasePoint(Bukkit.getPlayer(playerUniqueIdentifier));
    }

    private void deleteHistoryRows(@NotNull Set<UUID> changeUuids) {
        for (UUID changeUuid : changeUuids) {
            database.update(JailHistoryMapper.class, mapper -> mapper.delete(changeUuid))
                    .exceptionally(ex -> {
                        StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to delete jail history row "
                                + changeUuid + ": " + ex.getMessage(), NamedTextColor.RED));
                        return null;
                    });
        }
    }

    /**
     * Brings a fugitive back into custody without sentencing them again.
     * <p>
     * The sentence they escaped is the sentence they go back to serving, lengthened by the time
     * they spent at large (see {@link #bookBackIntoSentence}). Nothing the officer typed is read:
     * the law fixes the penalty, and the plugin works it out. Resuming the sentence is also what
     * keeps the property room honest - one jailing means one set of belongings, and there is never
     * a second set to reconcile against the first.
     * <p>
     * This is the arrest form: an officer brought them in, so it pays out and walks them to the
     * cell. {@link #recaptureFugitive} is the same booking without either.
     */
    private @NotNull JailResult recapture(
            @NotNull JailingEntry entry,
            @Nullable String reason,
            @Nullable String metadata,
            @NotNull Location teleportLocation,
            boolean absent
    ) {
        Player jailed = entry.processed();
        Player officer = entry.officer();
        Region region = entry.region();
        UUID jailedUniqueIdentifier = jailed.getUniqueId();

        if (!activeSentences.containsKey(jailedUniqueIdentifier)) {
            // Raced a release between the check above and here: there is no sentence to resume, and
            // starting one from a recapture would be inventing a sentence nobody handed down.
            plugin.getJailNotificationService().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        String recaptureReason = reason != null ? reason : "N/A";

        bookBackIntoSentence(jailed, officer.getUniqueId().toString(), recaptureReason, metadata,
                officer.getUniqueId(), region, absent)
                .thenAccept(atLargeMs -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    // Told once the time at large is on the sentence, so the total is the real one.
                    if (!officer.getUniqueId().equals(jailedUniqueIdentifier) && officer.isOnline()) {
                        Messages.send(officer, MessageKeys.JAIL_RECAPTURED_WITH_TIME_AT_LARGE,
                                Messages.value("player", jailed.getName()),
                                Messages.value("at_large", DurationUtil.format(atLargeMs)),
                                Messages.value("remaining", DurationUtil.format(
                                        getRemainingSentenceMs(jailedUniqueIdentifier).orElse(0L))));
                    }
                }))
                .exceptionally(ex -> {
                    logRecaptureFailure(jailed, ex);
                    // The prisoner is already in the cell: the officer must know it did not
                    // register, so they can retry instead of assuming success.
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (officer.isOnline()) {
                            Messages.send(officer, MessageKeys.JAIL_SENTENCE_NOT_RECORDED, Messages.value("player", jailed.getName()));
                        }
                    });
                    return null;
                });

        deliverIntoCustody(jailed, teleportLocation, absent);

        return JailResult.success(region);
    }

    @Override
    public @NotNull CompletableFuture<Void> recaptureFugitive(
            @NotNull Player prisoner,
            @NotNull String actorIdentifier,
            @NotNull String reason
    ) {
        return bookBackIntoSentence(prisoner, actorIdentifier, reason, null, null, null, !prisoner.isOnline())
                .<Void>thenApply(_ -> null)
                .exceptionally(ex -> {
                    logRecaptureFailure(prisoner, ex);
                    return null;
                });
    }

    /**
     * The recapture itself, however it happened - cuffed at the gate, or dead in a ditch and
     * respawned into solitary.
     * <p>
     * Every recapture goes through here, because every one of them owes the same five things: the
     * haul they were carrying at large is seized, the event is filed, the escape charge is answered
     * for, the time they spent at large goes onto the sentence, and the clock they stopped starts
     * again. Leaving any path to do its own subset is how a fugitive comes back into custody still
     * wanted for having escaped - and is arrested for it again the moment they walk out of the gate.
     *
     * @param absent whether the prisoner is not here to be moved or searched; their next login
     *               resumes the clock instead
     * @return the time at large added to the sentence, once it is on it and the recapture is filed
     */
    private @NotNull CompletableFuture<Long> bookBackIntoSentence(
            @NotNull Player prisoner,
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @Nullable String metadata,
            @Nullable UUID payoutOfficerUniqueIdentifier,
            @Nullable Region payoutRegion,
            boolean absent
    ) {
        UUID prisonerUniqueIdentifier = prisoner.getUniqueId();
        ActiveSentence sentenceRow = activeSentences.get(prisonerUniqueIdentifier);
        if (sentenceRow == null) {
            return CompletableFuture.completedFuture(0L); // nothing to be recaptured into
        }

        String jailRegionIdentifier = sentenceRow.getJailRegionIdentifier() != null
                ? sentenceRow.getJailRegionIdentifier()
                : "unknown";

        if (!absent) {
            // Before anything moves them: what is dropped belongs where they were caught, not in
            // the cell they are about to be put in.
            inventoryVault.seizeOnRecapture(prisoner);
        }

        CompletableFuture<Void> recorded = plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(prisonerUniqueIdentifier)
                // Both the entry and the wanted clear fire synchronous Bukkit events, so main
                // thread; an uncached record completes this future on a DB thread.
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    // Read before recordRecapture settles them: the escape charge and whatever was
                    // filed while at large.
                    List<WantedLevelHistoryEntryDto> charges = WantedChargeLedger.outstandingEntries(criminalRecord);

                    var dto = criminalRecord.recordRecapture(actorIdentifier, reason, jailRegionIdentifier, metadata);
                    jailHistoryDtos.add(dto);
                    saveHistoryRow(dto, "the recapture of " + prisonerUniqueIdentifier);

                    // The jail booking them back in when an officer brings them, otherwise the one
                    // they escaped from.
                    Region finingJail = payoutRegion != null ? payoutRegion : findJail(jailRegionIdentifier).orElse(null);
                    levyFines(prisonerUniqueIdentifier, finingJail, jailRegionIdentifier, charges,
                            dto.changeUuid(), dto.reason());
                    events.publish(new PlayerRecapturedEvent(dto, prisoner, absent));

                    // Read before the clear below takes it to zero: what the capture was worth
                    // depends on how wanted they were when they were brought in.
                    if (payoutOfficerUniqueIdentifier != null && payoutRegion != null) {
                        plugin.getPolicePayouts().forArrest(payoutOfficerUniqueIdentifier,
                                prisonerUniqueIdentifier, payoutRegion, criminalRecord.getWantedLevel());
                    }

                    clearWantedOnCustody(criminalRecord, actorIdentifier, reason, prisoner.getName());
                }));

        // Recapture is the only place fugitive status is cleared. The escape's penalty is a minute
        // in jail for each minute at large, so what the escape ran up goes onto the sentence now.
        Executor mainThread = task -> plugin.getServer().getScheduler().runTask(plugin, task);
        CompletableFuture<Long> timeAtLargeAdded = fugitiveManager.endEscape(prisonerUniqueIdentifier)
                .thenApplyAsync(atLargeMs -> {
                    adjustSentence(prisonerUniqueIdentifier, SentenceAdjustment.ADD, atLargeMs,
                            FugitiveManagerImp.ESCAPE_ACTOR, "Time at large after escaping");
                    return atLargeMs;
                }, mainThread);

        // The clock only runs for somebody who is here to serve it; a login resumes the rest.
        if (!absent) {
            resumeSentence(prisonerUniqueIdentifier);
        }

        applyJailedGroups(prisonerUniqueIdentifier, true);

        StyledLog.info(plugin.getComponentLogger(), jailLog("Recaptured " + prisonerUniqueIdentifier
                + " into their existing sentence (" + actorIdentifier + ": " + reason + ")", NamedTextColor.GREEN));

        return recorded.thenCombine(timeAtLargeAdded, (_, atLargeMs) -> atLargeMs);
    }

    private void logRecaptureFailure(@NotNull Player prisoner, @NotNull Throwable throwable) {
        StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to record the recapture of "
                + prisoner.getName() + ": " + throwable.getMessage(), NamedTextColor.RED));
    }

    @Override
    public @NotNull List<String> getOutstandingWantedReasons(@NotNull CriminalRecord record) {
        return WantedChargeLedger.outstandingReasons(record);
    }

    @Override
    public void teleportToReleasePoint(@Nullable Player player) {
        if (player == null || !player.isOnline()) {
            // Released while away: nothing to move now. JailSentenceListener catches them on their
            // next join, which is also what covers a release that happened during a restart.
            return;
        }

        JailingConfig config;
        try {
            config = plugin.getJailingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }

        if (!config.isReleaseTeleportConfigured()) {
            return; // no release point set: prisoners walk out on their own
        }

        Location releasePoint = config.getReleaseTeleportLocation();
        if (releasePoint == null) {
            if (warnedAboutMissingReleaseWorld.compareAndSet(false, true)) {
                StyledLog.warn(plugin.getComponentLogger(), jailLog("release-teleport-world is set to '"
                        + config.getReleaseTeleportWorldName() + "' but no such world is loaded, so freed prisoners"
                        + " are being left where they stood. Check jailing-config.yml.", NamedTextColor.YELLOW));
            }
            return;
        }

        PluginTeleport.perform(player, releasePoint);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveAllSentences() {
        List<ActiveSentence> rows = new ArrayList<>(activeSentences.values());
        rows.forEach(this::advance);
        return saveSentenceRows(rows);
    }

    @Override
    public void saveAllSentencesOnShutdown() {
        if (activeSentences.isEmpty()) {
            return;
        }

        // Only the three working columns change while a sentence is served, so a targeted UPDATE
        // by primary key is enough. Waited for here: the server is going down, and the database
        // is closed only after this returns.
        List<ActiveSentence> rows = new ArrayList<>(activeSentences.values());
        rows.forEach(this::advance);

        try {
            database.batch(JailHistoryMapper.class, mapper -> {
                for (ActiveSentence row : rows) {
                    mapper.updateServing(
                            row.getChangeUuid(),
                            row.getRemainingMs() == null ? 0L : row.getRemainingMs(),
                            row.getCheckpointAtEpochMs() == null ? System.currentTimeMillis() : row.getCheckpointAtEpochMs(),
                            Boolean.TRUE.equals(row.getServing()));
                }
            }).join();
        } catch (Exception exception) {
            StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to flush jail sentences on shutdown: "
                    + exception.getMessage(), NamedTextColor.RED));
            return;
        }

        StyledLog.info(plugin.getComponentLogger(), jailLog("Flushed " + rows.size() + " active sentence(s) on shutdown.", NamedTextColor.GREEN));

        // Belongings the property room took but could not store live only in memory until this
        // runs, so it goes down the same thread and the same connection as the sentences.
        inventoryVault.flushPendingWritesOnShutdown();
    }

    @Override
    public @NotNull List<JailHistoryDto> getJailHistoryDtos() {
        return jailHistoryDtos;
    }

    @Override
    public @NotNull List<JailHistoryDto> getJailHistoryDtos(@NotNull Player player) {
        UUID playerId = player.getUniqueId();
        return jailHistoryDtos.stream()
                .filter(dto -> dto.criminalUniqueIdentifier().equals(playerId))
                .toList();
    }

    @Override
    public @NotNull JailResult jailPlayer(
            @NotNull JailingEntry entry,
            @Nullable String reason,
            long sentenceMs
    ) {
        return jailPlayer(entry, reason, sentenceMs, null);
    }

    @Override
    public @NotNull JailResult jailPlayer(
            @NotNull JailingEntry entry,
            @Nullable String reason,
            long sentenceMs,
            @Nullable String metadata
    ) {
        var jailed = entry.processed();

        var region = entry.region();

        var officer = entry.officer();

        // An absent prisoner can be sentenced too: custody does not end because the suspect pulled
        // the plug. Everything that needs their body - the teleport - is deferred to their next
        // login, which delivers them to this region's teleport point and resumes the clock.
        boolean absent = !jailed.isOnline();

        var isFugitive = this.fugitiveManager.isFugitive(jailed);
        long owedOnExistingSentenceMs = getRemainingSentenceMs(jailed.getUniqueId()).orElse(0L);

        // Only fugitives may be jailed while already sentenced (recapture).
        if (!isFugitive && owedOnExistingSentenceMs > 0L) {
            plugin.getJailNotificationService().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        Optional<Location> teleportLocation = region.getTeleportFlagLocation();


        if(isFugitive){
            var solitaryRegion = findSolitaryConfinementForJail(region);
            if(solitaryRegion.isPresent()){
                teleportLocation = solitaryRegion.get().getTeleportFlagLocation();
            }else{
                Messages.send(officer, MessageKeys.JAIL_NO_SOLITARY, Messages.value("jail", region.getIdentifier()),
                        Messages.value("player", jailed.getName()));
                Messages.send(officer, MessageKeys.JAIL_CONTACT_STAFF);
                return JailResult.noRegionsAvailable();
            }
        }

        if (teleportLocation.isEmpty()) {
            Messages.send(officer, MessageKeys.JAIL_NO_TELEPORT_LOCATION, Messages.value("jail", region.getIdentifier()));
            Messages.send(officer, MessageKeys.JAIL_CONTACT_STAFF);
            return JailResult.noTeleportLocation();
        }

        // A fugitive is not sentenced again. The sentence they ran from is still owed, and being
        // caught picks it back up with the time at large added. The officer's sentence length is
        // not read here - the dialog does not even ask a fugitive's officer for one.
        if (owedOnExistingSentenceMs > 0L) {
            return recapture(entry, reason, metadata, teleportLocation.get(), absent);
        }

        // Checked only now, because a recapture reads no length. The jailing form already refuses
        // a zero length, but the public API must refuse it too: a zero-length sentence expires on the
        // next tick and zeroes the wanted level.
        if (sentenceMs <= 0) {
            Messages.send(officer, MessageKeys.JAIL_SENTENCE_TOO_SHORT);
            return JailResult.invalidSentence();
        }

        plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(jailed.getUniqueId())
                // recordJail fires PlayerJailedEvent, so it must run on the main thread: an uncached
                // record completes this future on a DB thread.
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    // Read before recordJail, which settles every outstanding charge: after it there
                    // is nothing left to add the fines up from.
                    List<WantedLevelHistoryEntryDto> charges = WantedChargeLedger.outstandingEntries(criminalRecord);

                    var dto = criminalRecord.recordJail(
                            officer.getUniqueId().toString(),
                            reason != null ? reason : "N/A",
                            region.getIdentifier(),
                            sentenceMs,
                            metadata,
                            jailed,
                            region
                    );

                    jailHistoryDtos.add(dto);

                    // The persisted JAIL row is also the active sentence: same entity, one write path.
                    ActiveSentence sentenceRow = new ActiveSentence(historyRowOf(dto));

                    if (absent) {
                        // Sentenced in absentia: the clock must not run while they are gone. Their
                        // next login resumes it and teleports them to the facility.
                        sentenceRow.setServing(Boolean.FALSE);
                    }

                    activeSentences.put(jailed.getUniqueId(), sentenceRow);

                    JailHistoryRow firstWrite = sentenceRow.toRow();
                    database.update(JailHistoryMapper.class, mapper -> mapper.upsert(firstWrite))
                            .exceptionally(ex -> {
                                StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to save the jail sentence row of "
                                        + jailed.getName() + "; keeping it in memory and retrying on autosave. Cause: "
                                        + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });

                    // Prisoners serve with nothing on them, and what they were carrying is held
                    // until this sentence's release hands it back. One prisoner, one set: a
                    // fugitive is recaptured into the sentence they ran from rather than a new one,
                    // so this is the only place belongings are ever taken for them. An absent
                    // prisoner is searched on their next login instead.
                    inventoryVault.confiscate(dto.changeUuid(), jailed.getUniqueId());

                    levyFines(jailed.getUniqueId(), region, region.getIdentifier(), charges,
                            dto.changeUuid(), dto.reason());

                    // Read before the release below clears it: what the arrest was worth depends
                    // on how wanted they were when they were brought in, and a moment later that
                    // is zero for everyone.
                    plugin.getPolicePayouts().forArrest(
                            officer.getUniqueId(), jailed.getUniqueId(), region, criminalRecord.getWantedLevel());

                    clearWantedOnCustody(criminalRecord, officer.getUniqueId().toString(),
                            dto.reason() != null ? dto.reason() : "N/A", jailed.getName());
                }))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to record jailing of "
                            + jailed.getName() + ": " + ex.getMessage(), NamedTextColor.RED));
                    // The player is already teleported: the officer must know the sentence did not
                    // register so they can retry instead of assuming success.
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (officer.isOnline()) {
                            Messages.send(officer, MessageKeys.JAIL_SENTENCE_NOT_RECORDED, Messages.value("player", jailed.getName()));
                        }
                    });
                    return null;
                });


        deliverIntoCustody(jailed, teleportLocation.get(), absent);

        if (isFugitive) {
            // Recapture is the only place fugitive status is cleared.
            fugitiveManager.clearFugitive(jailed);
        }

        // The groups follow the sentence, not the body: an absent prisoner is grouped now too.
        applyJailedGroups(jailed.getUniqueId(), true);

        return JailResult.success(region);
    }

    /**
     * Hands the fines of the charges a jailing answered for to {@link FineDebts}, which decides
     * whether and to whom they are owed. Never a precondition for the jailing, which has happened.
     *
     * @param jail           the jail whose government is owed, or null when it cannot be found
     * @param jailIdentifier the jail, for the console
     * @param charges        the charges the jailing answered for, read before it settled them
     * @param jailingReason  what the fine is for when none of its charges says
     */
    private void levyFines(
            @NotNull UUID prisoner,
            @Nullable Region jail,
            @NotNull String jailIdentifier,
            @NotNull List<WantedLevelHistoryEntryDto> charges,
            @NotNull UUID jailChangeUuid,
            @Nullable String jailingReason
    ) {
        long fineCents = WantedChargeLedger.fineCents(charges);
        if (fineCents <= 0L) {
            return;
        }
        String reason = WantedChargeLedger.fineReason(charges);
        if (reason == null) {
            reason = jailingReason;
        }
        try {
            plugin.getFineDebts().levy(prisoner, plugin.getPayingGovernment().of(jail), jailIdentifier,
                    fineCents, jailChangeUuid, reason);
        } catch (IllegalStateException notReady) {
            StyledLog.warn(plugin.getComponentLogger(), "Fines", "A fine of " + fineCents + " cents on " + prisoner
                    + " was not levied: fines were not loaded yet.");
        }
    }

    /** The jail region with this id, matched the way every other jail lookup here matches it. */
    private @NotNull Optional<Region> findJail(@NotNull String jailIdentifier) {
        return policeRegionManager.getPoliceRegions(PoliceFlagType.JAIL).stream()
                .filter(jail -> jailIdentifier.equalsIgnoreCase(jail.getIdentifier()))
                .findFirst();
    }

    /**
     * The persistable row behind a history entry. One mapping, so a new column is added once rather
     * than in each of the three places an entry is written.
     */
    private static @NotNull JailHistoryRow historyRowOf(@NotNull JailHistoryDto dto) {
        return new JailHistoryRow(
                dto.changeUuid(),
                dto.criminalUniqueIdentifier(),
                dto.eventType().getId(),
                dto.eventAtEpochMs(),
                dto.actorIdentifier(),
                dto.reason(),
                dto.jailRegionIdentifier(),
                dto.sentenceLengthMs(),
                null,
                dto.metadata(),
                dto.remainingMs(),
                dto.checkpointAtEpochMs(),
                dto.serving());
    }

    /** Writes a history entry, best effort; the in-memory list is the copy players read from. */
    private void saveHistoryRow(@NotNull JailHistoryDto dto, @NotNull String describeEntry) {
        JailHistoryRow row = historyRowOf(dto);
        database.update(JailHistoryMapper.class, mapper -> mapper.upsert(row))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to save " + describeEntry
                            + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    /**
     * Answers for everything on the record up to this moment - the same doctrine the charge ledger
     * reads history by - so the wanted level clears when the cell door shuts, not when the sentence
     * ends. Through the single wanted-mutation entry point: ledgered, and fires the event.
     */
    private void clearWantedOnCustody(
            @NotNull CriminalRecord criminalRecord,
            @NotNull String actorIdentifier,
            @NotNull String reason,
            @NotNull String prisonerName
    ) {
        criminalRecord.release(actorIdentifier, reason);
        plugin.getPlayerRecordManager().saveCriminalRecord(criminalRecord)
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), jailLog("Failed to persist the wanted-level reset of "
                            + prisonerName + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });
    }

    /**
     * Hands a prisoner over to the facility: cuffs off, leash cut, and through the gate.
     * <p>
     * The leash dies FIRST, synchronously: the registry removal is async, and a still-ticking leash
     * would see the delivered prisoner far from the officer and snap them right back out of the
     * jail. The teleport goes through the pass, because the prisoner is still flagged processed and
     * cuffed at this instant and the custody guards would refuse a bare one.
     */
    private void deliverIntoCustody(@NotNull Player jailed, @NotNull Location teleportLocation, boolean absent) {
        plugin.getToolRegistry().removeEffect(jailed.getUniqueId(), HandCuffsImp.class);

        if (absent) {
            return; // nothing to move; their next login delivers them
        }

        HandCuffsImp.releaseLeash(jailed.getUniqueId());
        PluginTeleport.perform(jailed, teleportLocation);
    }

    /**
     * Adds or removes the configured jailed permission groups, best effort and offline-capable:
     * the groups follow the sentence - on when it starts, off when it ends, whoever ends it.
     */
    private void applyJailedGroups(@NotNull UUID playerUniqueIdentifier, boolean nowJailed) {
        List<String> groups;
        try {
            groups = plugin.getPermissionsConfig().getJailedGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (nowJailed) {
            plugin.getPermissionService().addToGroups(playerUniqueIdentifier, groups);
        } else {
            plugin.getPermissionService().removeFromGroups(playerUniqueIdentifier, groups);
        }
    }

    @Override
    public @NotNull Optional<Region> findSolitaryConfinementForJail(@NotNull Region jailRegion) {
        return plugin.getPoliceRegionManager()
                .getPoliceRegions(PoliceFlagType.SOLITARY_CONFINEMENT)
                .stream()
                .filter(solitary -> isSolitaryForJail(solitary, jailRegion.getIdentifier()))
                .findAny();
    }

    private boolean isSolitaryForJail(@NotNull Region solitaryRegion, @NotNull String jailId) {
        var flagRegistry = plugin.getPoliceRegionFlagRegister();
        var flag = flagRegistry.getSolitaryConfinementJailFlag();

        // Not logged: this is a predicate run over every region while looking one up.
        String value = solitaryRegion.getWorldGuardRegion().getFlag(flag);

        return jailId.equalsIgnoreCase(value);
    }

    @Override
    public @NotNull Optional<Region> findJailForProcessingRoom(@NotNull Region processingRoom) {
        Objects.requireNonNull(processingRoom, "processingRoom");

        String boundJailId = processingRoom.getWorldGuardRegion()
                .getFlag(plugin.getPoliceRegionFlagRegister().getProcessingRoomJailFlag());

        if (boundJailId != null && !boundJailId.isBlank()) {
            Optional<Region> bound = policeRegionManager.getPoliceRegions(PoliceFlagType.JAIL)
                    .stream()
                    .filter(jail -> boundJailId.equalsIgnoreCase(jail.getIdentifier()))
                    .filter(jail -> jail.getTeleportFlagLocation().isPresent())
                    .findAny();
            if (bound.isPresent()) {
                return bound;
            }
        }

        // Unflagged room, or a flag naming a jail that has since gone away: fall back to whatever
        // jail is usable, preferring this room's own world so a surrender does not send somebody
        // across the server.
        World world = plugin.getServer().getWorld(processingRoom.getWorldUniqueIdentifier());
        if (world != null) {
            Optional<Region> sameWorld = findAvailableJailRegion(PoliceFlagType.JAIL, world);
            if (sameWorld.isPresent()) {
                return sameWorld;
            }
        }

        return findAvailableJailRegion(PoliceFlagType.JAIL);
    }

    @Override
    public @NotNull FugitiveManager getFugitiveManager() {
        return this.fugitiveManager;
    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceFlagType type) {
        Objects.requireNonNull(type, "type");

        Collection<Region> regions = policeRegionManager.getPoliceRegions(type);
        return regions.stream()
                .filter(region -> region.getTeleportFlagLocation().isPresent())
                .findFirst();
    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(
            @NotNull PoliceFlagType type,
            @NotNull World world
    ) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Collection<Region> regions = policeRegionManager.getPoliceRegions(type, world);
        return regions.stream()
                .filter(region -> region.getTeleportFlagLocation().isPresent())
                .findFirst();
    }

    @Override
    public boolean isInJailRegion(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return getCurrentJailType(player).isPresent();
    }

    @Override
    public boolean isJailed(@NotNull UUID uuid) {
        return getRemainingSentenceMs(uuid).orElse(0L) > 0L;
    }

    @Override
    public @NotNull Optional<PoliceFlagType> getCurrentJailType(@NotNull Player player) {
        Objects.requireNonNull(player, "player");

        Location location = player.getLocation();
        var regionsAtPlayer = regionService.getRegionsAt(location.getBlock());

        for (Region region : regionsAtPlayer) {
            for (PoliceFlagType type : PoliceFlagType.values()) {
                if (policeRegionManager.isPoliceRegionOfType(region, type)) {
                    return Optional.of(type);
                }
            }
        }

        return Optional.empty();
    }

    private long taskIntervalMillis() {
        try {
            return plugin.getJailingConfig().getSentenceTaskIntervalMillis();
        } catch (IllegalStateException notLoaded) {
            return FALLBACK_TASK_INTERVAL_MS;
        }
    }

    private long autosaveIntervalMillis() {
        try {
            return plugin.getJailingConfig().getSentenceAutosaveIntervalMillis();
        } catch (IllegalStateException notLoaded) {
            return FALLBACK_AUTOSAVE_INTERVAL_MS;
        }
    }
}
