package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.SentenceSnapshot;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionFlagRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PayingGovernment;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.economy.PolicePayouts;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.util.PluginTeleport;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.FugitiveManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingEntry;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.PlayerRecapturedEvent;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryVault;

/**
 * Implementation of {@link JailingManager} that uses {@link PoliceRegionManager}
 * to find jail regions and teleport players to them.
 * <p>
 * Sentences follow a <em>time served</em> model: the player's most recent {@code JAIL} history row
 * doubles as their active sentence, and its working columns ({@code remainingMs},
 * {@code checkpointAtEpochMs}, {@code serving}) are advanced only while the player is online and
 * not a fugitive. A repeating serving task advances online prisoners, detects expiry and
 * periodically autosaves; reads advance the clock too, so remaining time is exact at any instant.
 */
public final class JailingManagerImp implements JailingManager {

    private static final @NotNull String EXPIRY_ACTOR = PlayerNames.SYSTEM_ACTOR_PREFIX + "expiry";
    private static final @NotNull String REDUCTION_ACTOR = PlayerNames.SYSTEM_ACTOR_PREFIX + "reduction";

    /**
     * What a sentence that ran out is released for, however the last of it went: waiting it out in
     * a cell, or working it off in the mine. The two are the same event to the prisoner - their
     * time is up - and the same line belongs on the record either way.
     */
    private static final @NotNull String SERVED_REASON = "Sentence served";

    /** Fallback timings for the unlikely case the jailing config failed to load. */
    private static final long FALLBACK_TASK_INTERVAL_MS = 1_000L;
    private static final long FALLBACK_AUTOSAVE_INTERVAL_MS = 60_000L;

    /** Keeps the unloaded-release-world complaint to once per server session. */
    private final @NotNull AtomicBoolean warnedAboutMissingReleaseWorld = new AtomicBoolean();

    private final @NotNull RegionService regionService;
    private final @NotNull HomelandDatabase database;
    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull Supplier<PermissionsSettings> permissionsConfig;
    private final @NotNull Supplier<PermissionService> permissionService;
    private final @NotNull Supplier<JailingSettings> jailingConfig;
    private final @NotNull Supplier<JailNotificationService> jailNotificationService;
    private final @NotNull Supplier<PolicePayouts> policePayouts;
    private final @NotNull Supplier<FineDebts> fineDebts;
    private final @NotNull Supplier<PayingGovernment> payingGovernment;
    private final @NotNull Supplier<ToolRegistry> toolRegistry;
    private final @NotNull Supplier<PoliceRegionManager> policeRegionManager;
    private final @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister;
    private final @NotNull EventPublisher events;
    private final @NotNull List<JailHistoryDto> jailHistoryDtos;

    private final @NotNull FugitiveManagerImp fugitiveManager;

    /** Holds what each jailing took off its prisoner, filed under that jailing. */
    private final @NotNull JailInventoryVault inventoryVault;

    /**
     * The active sentence per player: their latest {@code JAIL} row, as it is being served.
     */
    private final @NotNull Map<UUID, ActiveSentence> activeSentences = new ConcurrentHashMap<>();

    /** How long a booking may wait for a record or an escape to end before the mark on the prisoner is lifted. */
    private static final @NotNull Duration BOOKING_LIMIT = Duration.ofSeconds(30);

    /**
     * Prisoners a jailing has been accepted for whose sentence is not stored yet, each with the mark
     * of the booking that holds them. The sentence is written a tick after the jailing is accepted, so
     * a second officer's jailing inside that gap would otherwise find nobody serving and jail them
     * again. A mark is compared by identity: a booking whose mark was lifted and replaced by another's
     * is no longer the one booking them.
     */
    private final @NotNull Map<UUID, Object> jailingsInFlight = new ConcurrentHashMap<>();

    private @Nullable BukkitRunnable servingTask;
    private long lastAutosaveAt;

    public JailingManagerImp(
            @NotNull RegionService regionService,
            @NotNull HomelandDatabase database,
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<PermissionsSettings> permissionsConfig, @NotNull Supplier<PermissionService> permissionService,
            @NotNull Supplier<JailingSettings> jailingConfig, @NotNull Supplier<JailNotificationService> jailNotificationService,
            @NotNull Supplier<PolicePayouts> policePayouts, @NotNull Supplier<FineDebts> fineDebts,
            @NotNull Supplier<PayingGovernment> payingGovernment, @NotNull Supplier<ToolRegistry> toolRegistry,
            @NotNull Supplier<PoliceRegionManager> policeRegionManager, @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister,
            @NotNull EventPublisher events
    ) {
        this(regionService, database, plugin, logger, playerRecordManager, permissionsConfig, permissionService, jailingConfig,
                jailNotificationService, policePayouts, fineDebts, payingGovernment, toolRegistry, policeRegionManager,
                policeRegionFlagRegister, events,
                jailing -> new FugitiveManagerImp(jailing, plugin, logger, () -> database, playerRecordManager, permissionsConfig,
                        permissionService, jailingConfig, events));
    }

    /**
     * As the public constructor, with the fugitive manager built by {@code fugitives}, which a test
     * hands one of its own.
     */
    JailingManagerImp(
            @NotNull RegionService regionService,
            @NotNull HomelandDatabase database,
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<PermissionsSettings> permissionsConfig, @NotNull Supplier<PermissionService> permissionService,
            @NotNull Supplier<JailingSettings> jailingConfig, @NotNull Supplier<JailNotificationService> jailNotificationService,
            @NotNull Supplier<PolicePayouts> policePayouts, @NotNull Supplier<FineDebts> fineDebts,
            @NotNull Supplier<PayingGovernment> payingGovernment, @NotNull Supplier<ToolRegistry> toolRegistry,
            @NotNull Supplier<PoliceRegionManager> policeRegionManager, @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister,
            @NotNull EventPublisher events,
            @NotNull Function<JailingManagerImp, FugitiveManagerImp> fugitives
    ) {
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.database = Objects.requireNonNull(database, "database");
        this.plugin = plugin;
        this.logger = logger;
        this.playerRecordManager = playerRecordManager;
        this.permissionsConfig = permissionsConfig;
        this.permissionService = permissionService;
        this.jailingConfig = jailingConfig;
        this.jailNotificationService = jailNotificationService;
        this.policePayouts = policePayouts;
        this.fineDebts = fineDebts;
        this.payingGovernment = payingGovernment;
        this.toolRegistry = toolRegistry;
        this.policeRegionManager = policeRegionManager;
        this.policeRegionFlagRegister = policeRegionFlagRegister;
        this.events = Objects.requireNonNull(events, "events");
        this.jailHistoryDtos = new CopyOnWriteArrayList<>();
        this.fugitiveManager = fugitives.apply(this);
        this.inventoryVault = new JailInventoryVault(plugin, logger, jailNotificationService, () -> this, jailingConfig, database);
    }

    /** Puts a sentence in force as a load does, for a test that starts from somebody already serving. */
    void putActiveSentence(@NotNull UUID prisoner, @NotNull ActiveSentence sentence) {
        activeSentences.put(prisoner, sentence);
    }

    /**
     * The property room holding what jailings have taken off their prisoners.
     * <p>
     * Internal on purpose: belongings move on the events the manager already owns - a jailing, a
     * release - and the only outside caller is the join listener, settling what an offline prisoner
     * postponed.
     */
    public @NotNull JailInventoryVault inventoryVault() {
        return inventoryVault;
    }


    @Override
    public void load() {
        loadHistory();
    }

    /**
     * As {@link #load}, for the boot, whose record reads wait for the history.
     *
     * @return done once the history is in memory, or once its load has failed, which is logged here
     */
    public @NotNull CompletableFuture<Void> loadHistory() {
            // On a reload there may be live sentences in memory that advanced past the last autosave;
            // flush them first so reading the DB back does not rewind served time.
            CompletableFuture<Void> flushed = activeSentences.isEmpty()
                    ? CompletableFuture.completedFuture(null)
                    : saveAllSentences();

            return flushed
                    .thenCompose(_ -> database.query(JailHistoryMapper.class, JailHistoryMapper::selectAll))
                    .thenAccept(jailHistoryRows -> {
                        jailHistoryDtos.clear(); // clean for re-loading
                        activeSentences.clear();
                        for (JailHistoryEntity jailHistoryRow : jailHistoryRows) {
                            jailHistoryDtos.add(entryOf(jailHistoryRow));
                        }
                        restoreActiveSentences(jailHistoryRows);
                        StyledLog.info(logger, "Jail",
                                "Preloaded " + jailHistoryDtos.size() + " jail history entries, " + activeSentences.size() + " active sentence(s).");
                        startServingTask();
                        resumeOnlineSentences();
                    }).exceptionally(ex -> {
                        StyledLog.error(logger, "Jail", "Failed to preload jail history data", ex);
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
                            StyledLog.warn(logger, "Jail", "Failed to resume sentence of online prisoner "
                                    + online.getName(), ex);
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
    private void restoreActiveSentences(@NotNull Collection<JailHistoryEntity> jailHistoryRows) {
        Map<UUID, JailHistoryEntity> latestJailByPlayer = new HashMap<>();
        Map<UUID, Long> lastReleasedAtByPlayer = new HashMap<>();

        for (JailHistoryEntity row : jailHistoryRows) {
            UUID playerUniqueIdentifier = row.criminalUniqueIdentifier();
            if (JailHistoryDto.JailHistoryType.JAIL.id().equals(row.eventType())) {
                latestJailByPlayer.merge(playerUniqueIdentifier, row,
                        (a, b) -> a.eventAtEpochMs() >= b.eventAtEpochMs() ? a : b);
            } else if (JailHistoryDto.JailHistoryType.RELEASE.id().equals(row.eventType())) {
                lastReleasedAtByPlayer.merge(playerUniqueIdentifier, row.eventAtEpochMs(), Math::max);
            }
        }

        for (Map.Entry<UUID, JailHistoryEntity> jailing : latestJailByPlayer.entrySet()) {
            JailHistoryEntity latest = jailing.getValue();
            long lastReleasedAt = lastReleasedAtByPlayer.getOrDefault(jailing.getKey(), Long.MIN_VALUE);

            boolean stillOwed = lastReleasedAt < latest.eventAtEpochMs()
                    && latest.remainingMs() != null
                    && latest.remainingMs() > 0;

            if (!stillOwed) {
                continue;
            }

            // Restored paused, and with no release reason, which a JAIL row is never written with.
            JailHistoryEntity paused = new JailHistoryEntity(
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
            if (!row.serving()) {
                continue;
            }

            advance(row);
            if (row.remainingMs().isPresent() && row.remainingMs().getAsLong() <= 0) {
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
                    .filter(ActiveSentence::serving)
                    .toList());
        }
    }

    /**
     * Materializes elapsed serving time into the row: {@code remaining -= now - checkpoint}.
     * No-op while paused, and always driven by measured wall clock, never an assumed period.
     */
    private void advance(@NotNull ActiveSentence row) {
        if (!row.serving()) {
            return;
        }

        long now = System.currentTimeMillis();
        long remaining = row.remainingMs().orElse(0L);
        long delta = row.checkpointAtEpochMs().isEmpty() ? 0L : Math.max(0L, now - row.checkpointAtEpochMs().getAsLong());

        row.setRemainingMs(Math.max(0L, remaining - delta));
        row.setCheckpointAtEpochMs(now);
    }

    private @NotNull CompletableFuture<Void> saveSentenceRow(@NotNull ActiveSentence row) {
        JailHistoryEntity snapshot = row.toRow();
        return database.update(JailHistoryMapper.class, mapper -> mapper.upsert(snapshot))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to save sentence row for "
                            + row.criminalUniqueIdentifier(), ex);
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
        List<JailHistoryEntity> snapshots = rows.stream().map(ActiveSentence::toRow).toList();
        return database.batch(JailHistoryMapper.class, mapper -> snapshots.forEach(mapper::upsert))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to save the sentence rows of "
                            + snapshots.stream().map(row -> row.criminalUniqueIdentifier().toString())
                                    .collect(Collectors.joining(", ")), ex);
                    return null;
                });
    }

    @Override
    public @NotNull Optional<SentenceSnapshot> getActiveSentence(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(activeSentences.get(playerUniqueIdentifier))
                .map(ActiveSentence::toRow)
                .map(JailingManagerImp::entryOf)
                .map(SentenceSnapshotImp::of);
    }

    @Override
    public @NotNull OptionalLong getRemainingSentenceMs(@NotNull UUID playerUniqueIdentifier) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null) {
            return OptionalLong.empty();
        }
        advance(row);
        return OptionalLong.of(row.remainingMs().orElse(0L));
    }

    @Override
    public @NotNull CompletableFuture<Void> reduceSentence(@NotNull UUID playerUniqueIdentifier, long creditMs, @NotNull String reason) {
        Objects.requireNonNull(reason, "reason");
        return adjustSentence(playerUniqueIdentifier, SentenceAdjustment.REDUCE, creditMs, REDUCTION_ACTOR, reason);
    }

    @Override
    public @NotNull CompletableFuture<Void> adjustSentence(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull SentenceAdjustment adjustment,
            long amountMs,
            @NotNull String actorIdentifier,
            @NotNull String reason
    ) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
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
        long remaining = row.remainingMs().orElse(0L);

        long updated = SentenceArithmetic.appliedTo(adjustment, remaining, amountMs);
        row.setRemainingMs(updated);

        StyledLog.info(logger, "Jail", "Sentence of " + playerUniqueIdentifier + " adjusted ("
                + adjustment + " " + amountMs + " ms by " + actorIdentifier + ": " + reason + "), "
                + updated + " ms remaining.");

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
        if (row == null || !row.serving()) {
            return CompletableFuture.completedFuture(null);
        }

        advance(row);
        row.setServing(false);
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> resumeSentence(@NotNull UUID playerUniqueIdentifier) {
        ActiveSentence row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || row.serving()) {
            return CompletableFuture.completedFuture(null);
        }

        row.setServing(true);
        row.setCheckpointAtEpochMs(System.currentTimeMillis());
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> releaseSentence(@NotNull UUID playerUniqueIdentifier, @NotNull String actorIdentifier, @NotNull String reason) {
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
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
                    StyledLog.error(logger, "Jail", "Failed to clear fugitive status of released "
                            + playerUniqueIdentifier, ex);
                    return null;
                });

        applyJailedGroups(playerUniqueIdentifier, false);

        // Whatever the property room holds for them. Offline, it waits for their next login.
        inventoryVault.release(playerUniqueIdentifier);

        CompletableFuture<Void> rowSaved = saveSentenceRow(row);

        String jailRegionIdentifier = row.jailRegionIdentifier().orElse("unknown");
        long sentenceLengthMs = row.sentenceLengthMs().orElse(0L);

        // Record + event work happens on the main thread: recordRelease fires PlayerReleasedEvent.
        playerRecordManager.get()
                .getOrCreateCriminalRecord(playerUniqueIdentifier)
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    var releaseDto = criminalRecord.recordRelease(
                            actorIdentifier,
                            reason,
                            jailRegionIdentifier,
                            sentenceLengthMs,
                            Bukkit.getOfflinePlayer(playerUniqueIdentifier)
                    );

                    jailHistoryDtos.add(releaseDto);

                    saveHistoryRow(releaseDto, "the release of " + playerUniqueIdentifier);

                    // The wanted level is deliberately not touched here: it already cleared the
                    // moment they were jailed, and anything filed since - like the escape charge
                    // of a fugitive - stays owed after the sentence ends.
                    jailNotificationService.get().notifyReleased(playerUniqueIdentifier, jailRegionIdentifier, reason);
                    teleportToReleasePointOf(playerUniqueIdentifier);
                    StyledLog.info(logger, "Jail", "Released " + playerUniqueIdentifier + " (" + actorIdentifier + ": " + reason + ")");
                }))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to record release of " + playerUniqueIdentifier, ex);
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
     * No release row and no event. A sentence among them that is still running ends quietly -
     * groups off, belongings handed back, out through the release point - because a release
     * announced for a crime that officially never happened would be the crime announcing itself.
     * Only the freed player is told, with {@code jail.released-erased}: see
     * {@link #endSentenceQuietly} for how it reaches one who is offline. The record's own copy is
     * the caller's to erase. Must be called on the main thread.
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
        boolean released = active != null && changeUuids.contains(active.changeUuid());
        if (released) {
            endSentenceQuietly(playerUniqueIdentifier, MessageKeys.JAIL_RELEASED_ERASED);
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
     * off leaves nothing, it ends the same quiet way, and the freed player is told with
     * {@code jail.released-time-removed} that time was taken off and none is left to serve: the
     * jailing itself stays on their record. Must be called on the main thread.
     *
     * @param playerUniqueIdentifier whose jailing this is
     * @param jailChangeUuid         the jailing
     * @param reason                 its new reason
     * @param minutesToRemove        minutes to take off its sentence
     * @return the amended jailing, or empty when there is no such jailing
     */
    public @NotNull Optional<AmendedJailing> amendJailing(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull UUID jailChangeUuid,
            @NotNull String reason,
            long minutesToRemove
    ) {
        return amendJailing(playerUniqueIdentifier, jailChangeUuid, _ -> Optional.of(reason), minutesToRemove);
    }

    /**
     * The same amendment as {@link #amendJailing(UUID, UUID, String, long)}, leaving the reason as it is.
     *
     * @param playerUniqueIdentifier whose jailing this is
     * @param jailChangeUuid         the jailing
     * @param minutesToRemove        minutes to take off its sentence
     * @return the amended jailing, or empty when there is no such jailing
     */
    public @NotNull Optional<AmendedJailing> amendJailing(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull UUID jailChangeUuid,
            long minutesToRemove
    ) {
        return amendJailing(playerUniqueIdentifier, jailChangeUuid, JailHistoryDto::reason, minutesToRemove);
    }

    private @NotNull Optional<AmendedJailing> amendJailing(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull UUID jailChangeUuid,
            @NotNull Function<JailHistoryDto, Optional<String>> reasonAfter,
            long minutesToRemove
    ) {
        Optional<JailHistoryDto> currentRow = jailHistoryDtos.stream()
                .filter(dto -> dto.changeUuid().equals(jailChangeUuid))
                .findFirst();
        if (currentRow.isEmpty()) {
            return Optional.empty();
        }
        JailHistoryDto current = currentRow.orElseThrow();

        long removeMs = TimeUnit.MINUTES.toMillis(Math.max(0L, minutesToRemove));
        Optional<String> newReason = reasonAfter.apply(current);
        OptionalLong sentenceLengthMs = current.sentenceLengthMs().isEmpty()
                ? OptionalLong.empty()
                : OptionalLong.of(Math.max(0L, current.sentenceLengthMs().getAsLong() - removeMs));

        // A jailing that is not the running sentence has ended, so its working columns are settled:
        // nothing left, not serving. Writing back whatever the in-memory copy last held would store
        // a released jailing as still owing time.
        OptionalLong remainingMs = OptionalLong.of(0L);
        OptionalLong checkpointAtEpochMs = current.checkpointAtEpochMs();
        boolean serving = false;
        boolean released = false;

        ActiveSentence active = activeSentences.get(playerUniqueIdentifier);
        if (active != null && active.changeUuid().equals(jailChangeUuid)) {
            advance(active);
            long left = Math.max(0L, active.remainingMs().orElse(0L) - removeMs);
            newReason.ifPresentOrElse(active::setReason, active::clearReason);
            sentenceLengthMs.ifPresentOrElse(active::setSentenceLengthMs, active::clearSentenceLengthMs);
            active.setRemainingMs(left);

            remainingMs = OptionalLong.of(left);
            checkpointAtEpochMs = active.checkpointAtEpochMs();
            serving = active.serving();

            if (left <= 0L) {
                endSentenceQuietly(playerUniqueIdentifier, MessageKeys.JAIL_RELEASED_TIME_REMOVED);
                serving = false;
                released = true;
            }
        }

        JailHistoryDto amended = current.withSentenceState(newReason, sentenceLengthMs, remainingMs,
                checkpointAtEpochMs, serving);

        jailHistoryDtos.replaceAll(dto -> dto.changeUuid().equals(jailChangeUuid) ? amended : dto);
        saveHistoryRow(amended, "the amended jailing " + jailChangeUuid);
        return Optional.of(new AmendedJailing(amended, released));
    }

    /**
     * Ends a sentence the way {@link #releaseSentence} does - fugitive flag cleared, groups off,
     * belongings handed back, out through the release point - but files and announces nothing,
     * because the sentence is being erased rather than served.
     * <p>
     * Only the player is told, with the line the caller names, by the jail notices' own delivery,
     * as {@link #releaseSentence}'s notice is. Online, it is sent now. Offline, it goes to their
     * PlayerNotifications inbox, or else their EssentialsX mail, which they read on their next join;
     * a server with neither drops it. A blank line sends nothing.
     *
     * @param playerUniqueIdentifier whose sentence ends
     * @param freedLineKey           the {@code messages.yml} line that tells them why they are free
     */
    private void endSentenceQuietly(@NotNull UUID playerUniqueIdentifier, @NotNull String freedLineKey) {
        if (activeSentences.remove(playerUniqueIdentifier) == null) {
            return;
        }

        this.fugitiveManager.clearFugitive(playerUniqueIdentifier)
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to clear fugitive status of "
                            + playerUniqueIdentifier + " while erasing their sentence", ex);
                    return null;
                });
        applyJailedGroups(playerUniqueIdentifier, false);
        inventoryVault.release(playerUniqueIdentifier);
        teleportToReleasePointOf(playerUniqueIdentifier);
        // The player alone is told, so they know they may leave; nothing is announced or filed.
        Component freedLine = Messages.of(freedLineKey);
        if (!PlainTextComponentSerializer.plainText().serialize(freedLine).isBlank()) {
            jailNotificationService.get().notify(playerUniqueIdentifier, freedLine);
        }
    }

    private void deleteHistoryRows(@NotNull Set<UUID> changeUuids) {
        for (UUID changeUuid : changeUuids) {
            database.update(JailHistoryMapper.class, mapper -> mapper.delete(changeUuid))
                    .exceptionally(ex -> {
                        StyledLog.error(logger, "Jail", "Failed to delete jail history row "
                                + changeUuid, ex);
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
            @NotNull String reason,
            @NotNull Note note,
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
            jailNotificationService.get().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        Optional<CompletableFuture<Long>> booking = bookedOnce(jailedUniqueIdentifier,
                stillHeld -> bookBackIntoSentence(jailed, officer.getUniqueId().toString(), reason,
                        new ByOfficer(officer.getUniqueId(), region, note), absent, stillHeld));
        if (booking.isEmpty()) {
            // Another recapture of them is still being written: one booking, one set of fines and pay.
            jailNotificationService.get().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        booking.get()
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
        Objects.requireNonNull(prisoner, "prisoner");
        Objects.requireNonNull(actorIdentifier, "actorIdentifier");
        Objects.requireNonNull(reason, "reason");
        UUID prisonerUniqueIdentifier = prisoner.getUniqueId();
        return bookedOnce(prisonerUniqueIdentifier,
                stillHeld -> bookBackIntoSentence(prisoner, actorIdentifier, reason, new Unattended(), !prisoner.isOnline(), stillHeld))
                .map(booking -> booking
                        .<Void>thenApply(_ -> null)
                        .exceptionally(ex -> {
                            logRecaptureFailure(prisoner, ex);
                            return null;
                        }))
                // An officer's recapture of them is still being written, and it books them.
                .orElseGet(() -> CompletableFuture.completedFuture(null));
    }

    /**
     * Marks the prisoner in flight and runs a booking of them, lifting the mark when it ends, however it
     * ends: a throw, a failure, or no answer within {@link #BOOKING_LIMIT}. The limit ends the wait and
     * not the booking, which may still answer late; so the booking is handed whether its mark is still
     * held, and asks it on the main thread before it stores anything. A late answer then finds the mark
     * lifted, or another booking's, and books nothing: the officer was told it did not register. Empty,
     * with nothing run, when they are already marked: one booking, one set of fines and pay.
     */
    private <T> @NotNull Optional<CompletableFuture<T>> bookedOnce(
            @NotNull UUID prisonerUniqueIdentifier,
            @NotNull Function<BooleanSupplier, CompletableFuture<T>> booking
    ) {
        Object mark = new Object();
        if (jailingsInFlight.putIfAbsent(prisonerUniqueIdentifier, mark) != null) {
            return Optional.empty();
        }
        BooleanSupplier stillHeld = () -> jailingsInFlight.get(prisonerUniqueIdentifier) == mark;
        CompletableFuture<T> bounded;
        try {
            bounded = database.within(booking.apply(stillHeld), BOOKING_LIMIT);
        } catch (RuntimeException ex) {
            jailingsInFlight.remove(prisonerUniqueIdentifier, mark);
            throw ex;
        }
        bounded.whenComplete((_, _) -> jailingsInFlight.remove(prisonerUniqueIdentifier, mark));
        return Optional.of(bounded);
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
            @NotNull Capture capture,
            boolean absent,
            @NotNull BooleanSupplier stillHeld
    ) {
        UUID prisonerUniqueIdentifier = prisoner.getUniqueId();
        ActiveSentence sentenceRow = activeSentences.get(prisonerUniqueIdentifier);
        if (sentenceRow == null) {
            return CompletableFuture.completedFuture(0L); // nothing to be recaptured into
        }

        String jailRegionIdentifier = sentenceRow.jailRegionIdentifier().orElse("unknown");

        if (!absent) {
            // Before anything moves them: what is dropped belongs where they were caught, not in
            // the cell they are about to be put in.
            inventoryVault.seizeOnRecapture(prisoner);
        }

        CompletableFuture<Void> recorded = playerRecordManager.get()
                .getOrCreateCriminalRecord(prisonerUniqueIdentifier)
                // Both the entry and the wanted clear fire synchronous Bukkit events, so main
                // thread; an uncached record completes this future on a DB thread.
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!stillHeld.getAsBoolean()) {
                        // Past the booking's limit: its mark is lifted and nothing of it is filed.
                        return;
                    }
                    // Read before recordRecapture settles them: the escape charge and whatever was
                    // filed while at large.
                    List<WantedLevelHistoryEntryDto> charges = WantedChargeLedger.outstandingEntries(criminalRecord);

                    var dto = capture.note().recordRecapture(criminalRecord, actorIdentifier, reason, jailRegionIdentifier);
                    jailHistoryDtos.add(dto);
                    saveHistoryRow(dto, "the recapture of " + prisonerUniqueIdentifier);

                    // The jail booking them back in when an officer brings them, otherwise the one
                    // they escaped from.
                    Optional<Region> finingJail = switch (capture) {
                        case ByOfficer byOfficer -> Optional.of(byOfficer.jail());
                        case Unattended _ -> findJail(jailRegionIdentifier);
                    };
                    finingJail.ifPresentOrElse(
                            jail -> levyFines(prisonerUniqueIdentifier, jail, jailRegionIdentifier, charges, dto),
                            () -> levyFinesOwedToNoGovernment(prisonerUniqueIdentifier, jailRegionIdentifier, charges, dto));
                    events.publish(new PlayerRecapturedEvent(dto, prisoner, absent));

                    // Read before the clear below takes it to zero: what the capture was worth
                    // depends on how wanted they were when they were brought in.
                    if (capture instanceof ByOfficer byOfficer) {
                        policePayouts.get().forArrest(byOfficer.officer(),
                                prisonerUniqueIdentifier, byOfficer.jail(), criminalRecord.wantedLevel());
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

        StyledLog.info(logger, "Jail", "Recaptured " + prisonerUniqueIdentifier
                + " into their existing sentence (" + actorIdentifier + ": " + reason + ")");

        return recorded.thenCombine(timeAtLargeAdded, (_, atLargeMs) -> atLargeMs);
    }

    private void logRecaptureFailure(@NotNull Player prisoner, @NotNull Throwable throwable) {
        StyledLog.error(logger, "Jail", "Failed to record the recapture of "
                + prisoner.getName(), throwable);
    }

    @Override
    public @NotNull List<String> getOutstandingWantedReasons(@NotNull CriminalRecord record) {
        return WantedChargeLedger.outstandingReasons(record);
    }

    /** Moves the player with this id to the release point, when they are online. */
    private void teleportToReleasePointOf(@NotNull UUID playerUniqueIdentifier) {
        Optional.ofNullable(Bukkit.getPlayer(playerUniqueIdentifier)).ifPresent(this::teleportToReleasePoint);
    }

    @Override
    public void teleportToReleasePoint(@NotNull Player player) {
        if (!player.isOnline()) {
            // Released while away: nothing to move now. JailSentenceListener catches them on their
            // next join, which is also what covers a release that happened during a restart.
            return;
        }

        JailingSettings config;
        try {
            config = jailingConfig.get();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }

        if (!config.isReleaseTeleportConfigured()) {
            return; // no release point set: prisoners walk out on their own
        }

        Optional<Location> releasePoint = config.releaseTeleportLocation();
        if (releasePoint.isEmpty()) {
            if (warnedAboutMissingReleaseWorld.compareAndSet(false, true)) {
                StyledLog.warn(logger, "Jail", "release-teleport-world is set to '"
                        + config.releaseTeleportWorld() + "' but no such world is loaded, so freed prisoners"
                        + " are being left where they stood. Check jailing-config.yml.");
            }
            return;
        }

        PluginTeleport.perform(player, releasePoint.orElseThrow());
    }

    @Override
    public @NotNull CompletableFuture<Void> saveAllSentences() {
        List<ActiveSentence> rows = new ArrayList<>(activeSentences.values());
        rows.forEach(this::advance);
        return saveSentenceRows(rows);
    }

    @Override
    public void saveAllSentencesOnShutdown() {
        try {
            flushSentencesOnShutdown();
        } finally {
            // Belongings the property room took but could not store live only in memory until this
            // runs, so it goes down the same thread and the same connection as the sentences. It
            // runs whether or not a sentence was there to save, or was saved: a release takes the
            // sentence out of the active ones before the property room hands anything back.
            inventoryVault.flushPendingWritesOnShutdown();
        }
    }

    private void flushSentencesOnShutdown() {
        if (activeSentences.isEmpty()) {
            return;
        }

        // Only the three working columns change while a sentence is served, so a targeted UPDATE
        // by primary key is enough. Waited for here, for as long as closing the database waits for
        // its writes: the server is going down, and the database is closed only after this returns.
        List<ActiveSentence> rows = new ArrayList<>(activeSentences.values());
        rows.forEach(this::advance);

        try {
            database.awaitOnShutdown(database.batch(JailHistoryMapper.class, mapper -> {
                for (ActiveSentence row : rows) {
                    mapper.updateServing(
                            row.changeUuid(),
                            row.remainingMs().orElse(0L),
                            row.checkpointAtEpochMs().orElseGet(System::currentTimeMillis),
                            row.serving());
                }
            }));
        } catch (Exception exception) {
            StyledLog.error(logger, "Jail", "Failed to flush jail sentences on shutdown", exception);
            return;
        }

        StyledLog.info(logger, "Jail", "Flushed " + rows.size() + " active sentence(s) on shutdown.");
    }

    @Override
    public @NotNull List<JailHistoryDto> jailHistoryDtos() {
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
            @NotNull String reason,
            long sentenceMs
    ) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(reason, "reason");
        return jail(entry, reason, sentenceMs, new NoNote());
    }

    @Override
    public @NotNull JailResult jailPlayer(
            @NotNull JailingEntry entry,
            @NotNull String reason,
            long sentenceMs,
            @NotNull String metadata
    ) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(metadata, "metadata");
        return jail(entry, reason, sentenceMs, new Noted(metadata));
    }

    /** The note a jailing or a recapture is filed with, or none. */
    private sealed interface Note {
        @NotNull JailHistoryDto recordJail(
                @NotNull CriminalRecord record,
                @NotNull String actorIdentifier,
                @NotNull String reason,
                long sentenceMs,
                @NotNull Player jailed,
                @NotNull Region region);

        @NotNull JailHistoryDto recordRecapture(
                @NotNull CriminalRecord record,
                @NotNull String actorIdentifier,
                @NotNull String reason,
                @NotNull String jailRegionIdentifier);
    }

    private record NoNote() implements Note {
        @Override
        public @NotNull JailHistoryDto recordJail(@NotNull CriminalRecord record, @NotNull String actorIdentifier,
                                                  @NotNull String reason, long sentenceMs, @NotNull Player jailed,
                                                  @NotNull Region region) {
            return record.recordJail(actorIdentifier, reason, region.identifier(), sentenceMs, jailed, region);
        }

        @Override
        public @NotNull JailHistoryDto recordRecapture(@NotNull CriminalRecord record, @NotNull String actorIdentifier,
                                                       @NotNull String reason, @NotNull String jailRegionIdentifier) {
            return record.recordRecapture(actorIdentifier, reason, jailRegionIdentifier);
        }
    }

    private record Noted(@NotNull String text) implements Note {
        @Override
        public @NotNull JailHistoryDto recordJail(@NotNull CriminalRecord record, @NotNull String actorIdentifier,
                                                  @NotNull String reason, long sentenceMs, @NotNull Player jailed,
                                                  @NotNull Region region) {
            return record.recordJail(actorIdentifier, reason, region.identifier(), sentenceMs, text, jailed, region);
        }

        @Override
        public @NotNull JailHistoryDto recordRecapture(@NotNull CriminalRecord record, @NotNull String actorIdentifier,
                                                       @NotNull String reason, @NotNull String jailRegionIdentifier) {
            return record.recordRecapture(actorIdentifier, reason, jailRegionIdentifier, text);
        }
    }

    /** How a fugitive came back: an officer brought them to a jail, or they were found some other way. */
    private sealed interface Capture {
        @NotNull Note note();
    }

    /** Brought in by an officer, who is paid for it, to a jail. */
    private record ByOfficer(@NotNull UUID officer, @NotNull Region jail, @NotNull Note note) implements Capture {
    }

    /** Brought back without an officer: no payout, and the jail they escaped from. */
    private record Unattended() implements Capture {
        @Override
        public @NotNull Note note() {
            return new NoNote();
        }
    }

    private @NotNull JailResult jail(
            @NotNull JailingEntry entry,
            @NotNull String reason,
            long sentenceMs,
            @NotNull Note note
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

        // Only fugitives may be jailed while already sentenced (recapture). A booking still being
        // written is refused where it is marked, as one step.
        if (!isFugitive && owedOnExistingSentenceMs > 0L) {
            jailNotificationService.get().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        Optional<Location> teleportLocation = region.teleportFlagLocation();


        if(isFugitive){
            var solitaryRegion = findSolitaryConfinementForJail(region);
            if(solitaryRegion.isPresent()){
                teleportLocation = solitaryRegion.get().teleportFlagLocation();
            }else{
                Messages.send(officer, MessageKeys.JAIL_NO_SOLITARY, Messages.value("jail", region.identifier()),
                        Messages.value("player", jailed.getName()));
                Messages.send(officer, MessageKeys.JAIL_ASK_STAFF);
                return JailResult.noRegionsAvailable();
            }
        }

        if (teleportLocation.isEmpty()) {
            Messages.send(officer, MessageKeys.JAIL_NO_TELEPORT_LOCATION, Messages.value("jail", region.identifier()));
            Messages.send(officer, MessageKeys.JAIL_ASK_STAFF);
            return JailResult.noTeleportLocation();
        }

        // A fugitive is not sentenced again. The sentence they ran from is still owed, and being
        // caught picks it back up with the time at large added. The officer's sentence length is
        // not read here - the dialog does not even ask a fugitive's officer for one.
        if (owedOnExistingSentenceMs > 0L) {
            return recapture(entry, reason, note, teleportLocation.get(), absent);
        }

        // Checked only now, because a recapture reads no length. The jailing form already refuses
        // a zero length, but the public API must refuse it too: a zero-length sentence expires on the
        // next tick and zeroes the wanted level.
        if (sentenceMs <= 0) {
            Messages.send(officer, MessageKeys.JAIL_SENTENCE_TOO_SHORT);
            return JailResult.invalidSentence();
        }

        UUID jailedId = jailed.getUniqueId();
        Optional<CompletableFuture<Void>> booking = bookedOnce(jailedId, stillHeld -> {
            // Held until the main-thread step below has run, so a second jailing inside that gap is refused.
            CompletableFuture<Void> finished = new CompletableFuture<>();
            // Bounded, so a record that never arrives does not leave the mark behind for good.
            return database.within(playerRecordManager.get().getOrCreateCriminalRecord(jailedId), BOOKING_LIMIT)
                    // recordJail fires PlayerJailedEvent, so it must run on the main thread: an uncached
                    // record completes this future on a DB thread.
                    .thenCompose(criminalRecord -> {
                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            if (!stillHeld.getAsBoolean()) {
                                // Past the booking's limit: its mark is lifted, the officer was told it did
                                // not register, and a late record books nothing.
                                finished.complete(null);
                                return;
                            }
                            try {
                                storeJailing(criminalRecord, entry, reason, sentenceMs, note, absent);
                                finished.complete(null);
                            } catch (RuntimeException ex) {
                                // Half booked: the officer is told it did not register.
                                finished.completeExceptionally(ex);
                            }
                        });
                        return finished;
                    });
        });
        if (booking.isEmpty()) {
            jailNotificationService.get().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }
        booking.get()
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to record jailing of "
                            + jailed.getName(), ex);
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
     * Stores an accepted jailing, on the main thread: the jailing on their record, the sentence they
     * serve, what they carried, the fines of their charges, the arrest's pay and their wanted level
     * cleared.
     */
    private void storeJailing(@NotNull CriminalRecord criminalRecord, @NotNull JailingEntry entry, @NotNull String reason,
                              long sentenceMs, @NotNull Note note, boolean absent) {
        Player jailed = entry.processed();
        Player officer = entry.officer();
        Region region = entry.region();
        // Read before recordJail, which settles every outstanding charge: after it there
        // is nothing left to add the fines up from.
        List<WantedLevelHistoryEntryDto> charges = WantedChargeLedger.outstandingEntries(criminalRecord);

        String actorIdentifier = officer.getUniqueId().toString();
        var dto = note.recordJail(criminalRecord, actorIdentifier, reason, sentenceMs, jailed, region);

        jailHistoryDtos.add(dto);

        // The persisted JAIL row is also the active sentence: same entity, one write path.
        ActiveSentence sentenceRow = new ActiveSentence(historyRowOf(dto));

        if (absent) {
            // Sentenced in absentia: the clock must not run while they are gone. Their
            // next login resumes it and teleports them to the facility.
            sentenceRow.setServing(Boolean.FALSE);
        }

        activeSentences.put(jailed.getUniqueId(), sentenceRow);

        JailHistoryEntity firstWrite = sentenceRow.toRow();
        database.update(JailHistoryMapper.class, mapper -> mapper.upsert(firstWrite))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to save the jail sentence row of "
                            + jailed.getName() + "; keeping it in memory and retrying on autosave", ex);
                    return null;
                });

        // Prisoners serve with nothing on them, and what they were carrying is held
        // until this sentence's release hands it back. One prisoner, one set: a
        // fugitive is recaptured into the sentence they ran from rather than a new one,
        // so this is the only place belongings are ever taken for them. An absent
        // prisoner is searched on their next login instead.
        inventoryVault.confiscate(dto.changeUuid(), jailed.getUniqueId());

        levyFines(jailed.getUniqueId(), region, region.identifier(), charges, dto);

        // Read before the release below clears it: what the arrest was worth depends
        // on how wanted they were when they were brought in, and a moment later that
        // is zero for everyone.
        policePayouts.get().forArrest(
                officer.getUniqueId(), jailed.getUniqueId(), region, criminalRecord.wantedLevel());

        clearWantedOnCustody(criminalRecord, officer.getUniqueId().toString(),
                dto.reason().orElse("N/A"), jailed.getName());
    }

    /**
     * Hands the fines of the charges a jailing answered for to {@link FineDebts}, which decides
     * whether and to whom they are owed. Never a precondition for the jailing, which has happened.
     *
     * @param jail           the jail whose government is owed
     * @param jailIdentifier the jail, for the console
     * @param charges        the charges the jailing answered for, read before it settled them
     * @param jailing        the jailing, whose reason says what the fine is for when none of its charges does
     */
    private void levyFines(
            @NotNull UUID prisoner,
            @NotNull Region jail,
            @NotNull String jailIdentifier,
            @NotNull List<WantedLevelHistoryEntryDto> charges,
            @NotNull JailHistoryDto jailing
    ) {
        levyFines(prisoner, government -> government.of(jail), jailIdentifier, charges, jailing);
    }

    /** {@link #levyFines(UUID, Region, String, List, JailHistoryDto)} for a jail that cannot be found: no government is owed. */
    private void levyFinesOwedToNoGovernment(
            @NotNull UUID prisoner,
            @NotNull String jailIdentifier,
            @NotNull List<WantedLevelHistoryEntryDto> charges,
            @NotNull JailHistoryDto jailing
    ) {
        levyFines(prisoner, _ -> Optional.empty(), jailIdentifier, charges, jailing);
    }

    private void levyFines(
            @NotNull UUID prisoner,
            @NotNull Function<PayingGovernment, Optional<String>> governmentOf,
            @NotNull String jailIdentifier,
            @NotNull List<WantedLevelHistoryEntryDto> charges,
            @NotNull JailHistoryDto jailing
    ) {
        long fineCents = WantedChargeLedger.fineCents(charges);
        if (fineCents <= 0L) {
            return;
        }
        Optional<String> reason = WantedChargeLedger.fineReason(charges).or(jailing::reason);
        try {
            Optional<String> government = governmentOf.apply(payingGovernment.get());
            if (reason.isEmpty()) {
                fineDebts.get().levy(prisoner, government, jailIdentifier, fineCents, jailing.changeUuid());
            } else {
                fineDebts.get().levy(prisoner, government, jailIdentifier, fineCents, jailing.changeUuid(), reason.get());
            }
        } catch (IllegalStateException notReady) {
            StyledLog.warn(logger, "Fines", "A fine of " + fineCents + " cents on " + prisoner
                    + " was not levied: fines were not loaded yet.");
        }
    }

    /** The jail region with this id, matched the way every other jail lookup here matches it. */
    private @NotNull Optional<Region> findJail(@NotNull String jailIdentifier) {
        return policeRegionManager.get().getPoliceRegions(PoliceFlagType.JAIL).stream()
                .filter(jail -> jailIdentifier.equalsIgnoreCase(jail.identifier()))
                .findFirst();
    }

    /**
     * The persistable row behind a history entry. One mapping, so a new column is added once rather
     * than in each of the three places an entry is written.
     */
    public static @NotNull JailHistoryEntity historyRowOf(@NotNull JailHistoryDto dto) {
        return new JailHistoryEntity(
                dto.changeUuid(),
                dto.criminalUniqueIdentifier(),
                dto.eventType().id(),
                dto.eventAtEpochMs(),
                dto.actorIdentifier().orElse(null),
                dto.reason().orElse(null),
                dto.jailRegionIdentifier().orElse(null),
                dto.sentenceLengthMs().isPresent() ? dto.sentenceLengthMs().getAsLong() : null,
                null,
                dto.metadata().orElse(null),
                dto.remainingMs().isPresent() ? dto.remainingMs().getAsLong() : null,
                dto.checkpointAtEpochMs().isPresent() ? dto.checkpointAtEpochMs().getAsLong() : null,
                // A recapture or release keeps no clock, and its column is NULL, not false.
                dto.eventType() == JailHistoryDto.JailHistoryType.JAIL ? dto.serving() : null);
    }

    /** Writes a history entry, best effort; the in-memory list is the copy players read from. */
    private void saveHistoryRow(@NotNull JailHistoryDto dto, @NotNull String describeEntry) {
        JailHistoryEntity row = historyRowOf(dto);
        database.update(JailHistoryMapper.class, mapper -> mapper.upsert(row))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to save " + describeEntry, ex);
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
        playerRecordManager.get().saveCriminalRecord(criminalRecord)
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to persist the wanted-level reset of "
                            + prisonerName, ex);
                    return null;
                });
    }

    /**
     * Hands a prisoner over to the facility: cuffs off, leash cut, and through the gate.
     * <p>
     * The leash dies before the teleport: a still-ticking leash would see the delivered prisoner far
     * from the officer and snap them right back out of the jail. Taking the cuffs effect off stops
     * the leash at once when the registry holds the effect, and {@code releaseLeash} stops one it
     * does not hold. The teleport goes through the pass, because the prisoner is still flagged
     * processed and cuffed at this instant and the custody guards would refuse a bare one.
     */
    private void deliverIntoCustody(@NotNull Player jailed, @NotNull Location teleportLocation, boolean absent) {
        toolRegistry.get().removeEffect(jailed.getUniqueId(), HandCuffsImp.class);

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
            groups = permissionsConfig.get().jailedGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (nowJailed) {
            permissionService.get().addToGroups(playerUniqueIdentifier, groups);
        } else {
            permissionService.get().removeFromGroups(playerUniqueIdentifier, groups);
        }
    }

    @Override
    public @NotNull Optional<Region> findSolitaryConfinementForJail(@NotNull Region jailRegion) {
        return policeRegionManager.get()
                .getPoliceRegions(PoliceFlagType.SOLITARY_CONFINEMENT)
                .stream()
                .filter(solitary -> isSolitaryForJail(solitary, jailRegion.identifier()))
                .findAny();
    }

    private boolean isSolitaryForJail(@NotNull Region solitaryRegion, @NotNull String jailId) {
        var flagRegistry = policeRegionFlagRegister.get();
        var flag = flagRegistry.solitaryConfinementJailFlag();

        // Not logged: this is a predicate run over every region while looking one up.
        String value = solitaryRegion.worldGuardRegion().getFlag(flag);

        return jailId.equalsIgnoreCase(value);
    }

    @Override
    public @NotNull Optional<Region> findJailForProcessingRoom(@NotNull Region processingRoom) {
        Objects.requireNonNull(processingRoom, "processingRoom");

        String boundJailId = processingRoom.worldGuardRegion()
                .getFlag(policeRegionFlagRegister.get().processingRoomJailFlag());

        if (boundJailId != null && !boundJailId.isBlank()) {
            Optional<Region> bound = policeRegionManager.get().getPoliceRegions(PoliceFlagType.JAIL)
                    .stream()
                    .filter(jail -> boundJailId.equalsIgnoreCase(jail.identifier()))
                    .filter(jail -> jail.teleportFlagLocation().isPresent())
                    .findAny();
            if (bound.isPresent()) {
                return bound;
            }
        }

        // Unflagged room, or a flag naming a jail that has since gone away: fall back to whatever
        // jail is usable, preferring this room's own world so a surrender does not send somebody
        // across the server.
        World world = plugin.getServer().getWorld(processingRoom.worldUniqueIdentifier());
        if (world != null) {
            Optional<Region> sameWorld = findAvailableJailRegion(PoliceFlagType.JAIL, world);
            if (sameWorld.isPresent()) {
                return sameWorld;
            }
        }

        return findAvailableJailRegion(PoliceFlagType.JAIL);
    }

    @Override
    public @NotNull FugitiveManager fugitiveManager() {
        return this.fugitiveManager;
    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceFlagType type) {
        Objects.requireNonNull(type, "type");

        Collection<Region> regions = policeRegionManager.get().getPoliceRegions(type);
        return regions.stream()
                .filter(region -> region.teleportFlagLocation().isPresent())
                .findFirst();
    }

    @Override
    public @NotNull Optional<Region> findAvailableJailRegion(
            @NotNull PoliceFlagType type,
            @NotNull World world
    ) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(world, "world");

        Collection<Region> regions = policeRegionManager.get().getPoliceRegions(type, world);
        return regions.stream()
                .filter(region -> region.teleportFlagLocation().isPresent())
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

        Location location = Positions.of(player);
        var regionsAtPlayer = regionService.getRegionsAt(location.getBlock());

        for (Region region : regionsAtPlayer) {
            Optional<PoliceFlagType> type = policeTypeOf(region);
            if (type.isPresent()) {
                return type;
            }
        }

        return Optional.empty();
    }

    /** The first kind of police region the region is, in the order the kinds are declared. */
    private @NotNull Optional<PoliceFlagType> policeTypeOf(@NotNull Region region) {
        for (PoliceFlagType type : PoliceFlagType.values()) {
            if (policeRegionManager.get().isPoliceRegionOfType(region, type)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    private long taskIntervalMillis() {
        try {
            return jailingConfig.get().sentenceTaskIntervalMillis();
        } catch (IllegalStateException notLoaded) {
            return FALLBACK_TASK_INTERVAL_MS;
        }
    }

    private long autosaveIntervalMillis() {
        try {
            return jailingConfig.get().sentenceAutosaveIntervalMillis();
        } catch (IllegalStateException notLoaded) {
            return FALLBACK_AUTOSAVE_INTERVAL_MS;
        }
    }

    /** A stored jail history row as the entry the record holds. Its empty columns become empty values here only. */
    private static @NotNull JailHistoryDto entryOf(@NotNull JailHistoryEntity row) {
        return new JailHistoryDto(
                row.changeUuid(),
                row.criminalUniqueIdentifier(),
                JailHistoryDto.JailHistoryType.valueOf(row.eventType()),
                row.eventAtEpochMs(),
                Optional.ofNullable(row.actorIdentifier()),
                Optional.ofNullable(row.reason()),
                Optional.ofNullable(row.jailRegionIdentifier()),
                row.sentenceLengthMs() == null ? OptionalLong.empty() : OptionalLong.of(row.sentenceLengthMs()),
                Optional.ofNullable(row.metadata()),
                row.remainingMs() == null ? OptionalLong.empty() : OptionalLong.of(row.remainingMs()),
                row.checkpointAtEpochMs() == null ? OptionalLong.empty() : OptionalLong.of(row.checkpointAtEpochMs()),
                Boolean.TRUE.equals(row.serving())
        );
    }
}
