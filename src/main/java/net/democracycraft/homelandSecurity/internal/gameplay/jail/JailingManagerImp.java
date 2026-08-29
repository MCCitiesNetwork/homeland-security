package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.internal.util.PluginTeleport;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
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
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDaoRepository;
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
import java.util.concurrent.atomic.AtomicBoolean;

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
public class JailingManagerImp implements JailingManager {

    private static final String EXPIRY_ACTOR = "system:expiry";

    /** Fallback timings for the unlikely case the jailing config failed to load. */
    private static final long FALLBACK_TASK_INTERVAL_MS = 1_000L;
    private static final long FALLBACK_AUTOSAVE_INTERVAL_MS = 60_000L;

    /** Keeps the unloaded-release-world complaint to once per server session. */
    private final AtomicBoolean warnedAboutMissingReleaseWorld = new AtomicBoolean();

    private final PoliceRegionManager policeRegionManager;
    private final RegionService regionService;
    private final JailHistoryDaoRepository jailHistoryDaoRepository;
    private final HomelandSecurity plugin;
    private final @NotNull List<JailHistoryDto> jailHistoryDtos;
    private final @NotNull PlayerRecordManager recordManager;

    private final @NotNull FugitiveManagerImp fugitiveManager;

    /**
     * The active sentence per player: the mutable entity of their latest {@code JAIL} row.
     */
    private final Map<UUID, JailHistoryDaoImpl> activeSentences = new ConcurrentHashMap<>();

    private @Nullable BukkitRunnable servingTask;
    private long lastAutosaveAt;

    public JailingManagerImp(
            @NotNull PoliceRegionManager policeRegionManager,
            @NotNull RegionService regionService,
            @NotNull JailHistoryDaoRepository jailHistoryDaoRepository,
            @NotNull HomelandSecurity plugin
    ) {
        this.policeRegionManager = Objects.requireNonNull(policeRegionManager, "policeRegionManager");
        this.regionService = Objects.requireNonNull(regionService, "regionService");
        this.jailHistoryDaoRepository = jailHistoryDaoRepository;
        this.plugin = plugin;
        this.jailHistoryDtos = new CopyOnWriteArrayList<>();
        this.recordManager = plugin.getPlayerRecordManager();
        this.fugitiveManager = new FugitiveManagerImp(this, plugin);
    }


    @Override
    public void load() {
            // On a reload there may be live sentences in memory that advanced past the last autosave;
            // flush them first so reading the DB back does not rewind served time.
            CompletableFuture<Void> flushed = activeSentences.isEmpty()
                    ? CompletableFuture.completedFuture(null)
                    : saveAllSentences();

            flushed
                    .thenCompose(ignored -> jailHistoryDaoRepository.loadAllAsync())
                    .thenAccept(jailHistoryDaos -> {
                        jailHistoryDtos.clear(); // clean for re-loading
                        activeSentences.clear();
                        for (JailHistoryDao jailHistoryDao : jailHistoryDaos) {
                            jailHistoryDtos.add(JailHistoryDto.loadEntry(jailHistoryDao));
                        }
                        restoreActiveSentences(jailHistoryDaos);
                        plugin.getComponentLogger().info(Component.text()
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
                            plugin.getComponentLogger().warn(jailLog("Failed to resume sentence of online prisoner "
                                    + online.getName() + ": " + ex.getMessage(), NamedTextColor.RED));
                            return null;
                        });
            }
        });
    }

    /**
     * Rebuilds the active-sentence map from the latest history row per player.
     * <p>
     * Rows persisted as serving restore <em>paused</em>: the downtime between shutdown and now was
     * not served, and the sentence resumes when the player joins.
     */
    private void restoreActiveSentences(@NotNull Collection<JailHistoryDao> jailHistoryDaos) {
        Map<UUID, JailHistoryDao> latestByPlayer = new HashMap<>();
        for (JailHistoryDao dao : jailHistoryDaos) {
            latestByPlayer.merge(dao.getCriminalUniqueIdentifier(), dao,
                    (a, b) -> a.getEventAtEpochMs() >= b.getEventAtEpochMs() ? a : b);
        }

        for (JailHistoryDao latest : latestByPlayer.values()) {
            boolean isActiveJail = JailHistoryDto.JailHistoryType.JAIL.getId().equals(latest.getEventType())
                    && latest.getRemainingMs() != null
                    && latest.getRemainingMs() > 0;

            if (!isActiveJail) {
                continue;
            }

            JailHistoryDaoImpl entity = JailHistoryDaoImpl.builder()
                    .changeUuid(latest.getChangeUuid())
                    .criminalUniqueIdentifier(latest.getCriminalUniqueIdentifier())
                    .eventType(latest.getEventType())
                    .eventAtEpochMs(latest.getEventAtEpochMs())
                    .actorIdentifier(latest.getActorIdentifier())
                    .reason(latest.getReason())
                    .jailRegionIdentifier(latest.getJailRegionIdentifier())
                    .sentenceLengthMs(latest.getSentenceLengthMs())
                    .metadata(latest.getMetadata())
                    .remainingMs(latest.getRemainingMs())
                    .checkpointAtEpochMs(latest.getCheckpointAtEpochMs())
                    .serving(false)
                    .build();

            activeSentences.put(latest.getCriminalUniqueIdentifier(), entity);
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

        for (Map.Entry<UUID, JailHistoryDaoImpl> entry : activeSentences.entrySet()) {
            JailHistoryDaoImpl row = entry.getValue();
            if (!Boolean.TRUE.equals(row.getServing())) {
                continue;
            }

            advance(row);
            if (row.getRemainingMs() != null && row.getRemainingMs() <= 0) {
                expired.add(entry.getKey());
            }
        }

        for (UUID playerId : expired) {
            releaseSentence(playerId, EXPIRY_ACTOR, "Sentence served");
        }

        long now = System.currentTimeMillis();
        if (now - lastAutosaveAt >= autosaveIntervalMillis()) {
            lastAutosaveAt = now;
            for (JailHistoryDaoImpl row : activeSentences.values()) {
                if (Boolean.TRUE.equals(row.getServing())) {
                    saveSentenceRow(row);
                }
            }
        }
    }

    /**
     * Materializes elapsed serving time into the row: {@code remaining -= now - checkpoint}.
     * No-op while paused, and always driven by measured wall clock, never an assumed period.
     */
    private void advance(@NotNull JailHistoryDaoImpl row) {
        if (!Boolean.TRUE.equals(row.getServing())) {
            return;
        }

        long now = System.currentTimeMillis();
        long remaining = row.getRemainingMs() == null ? 0L : row.getRemainingMs();
        long delta = row.getCheckpointAtEpochMs() == null ? 0L : Math.max(0L, now - row.getCheckpointAtEpochMs());

        row.setRemainingMs(Math.max(0L, remaining - delta));
        row.setCheckpointAtEpochMs(now);
    }

    private @NotNull CompletableFuture<Void> saveSentenceRow(@NotNull JailHistoryDaoImpl row) {
        return jailHistoryDaoRepository.saveAsync(row)
                .<Void>thenApply(ignored -> null)
                .exceptionally(ex -> {
                    plugin.getComponentLogger().error(jailLog("Failed to save sentence row for "
                            + row.getCriminalUniqueIdentifier() + ": " + ex.getMessage(), NamedTextColor.RED));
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
    public @NotNull Optional<JailHistoryDao> getActiveSentence(@NotNull UUID playerUniqueIdentifier) {
        return Optional.ofNullable(activeSentences.get(playerUniqueIdentifier));
    }

    @Override
    public @NotNull OptionalLong getRemainingSentenceMs(@NotNull UUID playerUniqueIdentifier) {
        JailHistoryDaoImpl row = activeSentences.get(playerUniqueIdentifier);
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
        JailHistoryDaoImpl row = activeSentences.get(playerUniqueIdentifier);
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

        plugin.getComponentLogger().info(jailLog("Sentence of " + playerUniqueIdentifier + " adjusted ("
                + adjustment + " " + amountMs + " ms by " + actorIdentifier + ": " + reason + "), "
                + updated + " ms remaining.", NamedTextColor.GRAY));

        if (updated <= 0) {
            return releaseSentence(playerUniqueIdentifier, actorIdentifier, reason);
        }
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> pauseSentence(@NotNull UUID playerUniqueIdentifier) {
        JailHistoryDaoImpl row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || !Boolean.TRUE.equals(row.getServing())) {
            return CompletableFuture.completedFuture(null);
        }

        advance(row);
        row.setServing(false);
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> resumeSentence(@NotNull UUID playerUniqueIdentifier) {
        JailHistoryDaoImpl row = activeSentences.get(playerUniqueIdentifier);
        if (row == null || Boolean.TRUE.equals(row.getServing())) {
            return CompletableFuture.completedFuture(null);
        }

        row.setServing(true);
        row.setCheckpointAtEpochMs(System.currentTimeMillis());
        return saveSentenceRow(row);
    }

    @Override
    public @NotNull CompletableFuture<Void> releaseSentence(@NotNull UUID playerUniqueIdentifier, @NotNull String actorIdentifier, @NotNull String reason) {
        JailHistoryDaoImpl row = activeSentences.remove(playerUniqueIdentifier);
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
                    plugin.getComponentLogger().error(jailLog("Failed to clear fugitive status of released "
                            + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });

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

                    jailHistoryDaoRepository.saveAsync(
                                    JailHistoryDaoImpl.builder()
                                            .changeUuid(releaseDto.changeUuid())
                                            .criminalUniqueIdentifier(releaseDto.criminalUniqueIdentifier())
                                            .eventType(releaseDto.eventType().getId())
                                            .eventAtEpochMs(releaseDto.eventAtEpochMs())
                                            .actorIdentifier(releaseDto.actorIdentifier())
                                            .reason(releaseDto.reason())
                                            .jailRegionIdentifier(releaseDto.jailRegionIdentifier())
                                            .sentenceLengthMs(releaseDto.sentenceLengthMs())
                                            .metadata(releaseDto.metadata())
                                            .build())
                            .exceptionally(ex -> {
                                plugin.getComponentLogger().error(jailLog("Failed to save release entry for "
                                        + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });

                    // Serving the sentence clears the wanted level, through the single
                    // wanted-mutation entry point so the change is ledgered and fires the event.
                    criminalRecord.release(actorIdentifier, reason);
                    plugin.getPlayerRecordManager().saveCriminalRecord(criminalRecord)
                            .exceptionally(ex -> {
                                plugin.getComponentLogger().error(jailLog("Failed to persist wanted-level reset for "
                                        + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });

                    plugin.getJailNotificationService().notifyReleased(playerUniqueIdentifier, jailRegionIdentifier, reason);
                    teleportToReleasePoint(Bukkit.getPlayer(playerUniqueIdentifier));
                    plugin.getComponentLogger().info(jailLog("Released " + playerUniqueIdentifier + " (" + actorIdentifier + ": " + reason + ")", NamedTextColor.GREEN));
                }))
                .exceptionally(ex -> {
                    plugin.getComponentLogger().error(jailLog("Failed to record release of " + playerUniqueIdentifier + ": " + ex.getMessage(), NamedTextColor.RED));
                    return null;
                });

        return rowSaved;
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
                plugin.getComponentLogger().warn(jailLog("release-teleport-world is set to '"
                        + config.getReleaseTeleportWorldName() + "' but no such world is loaded, so freed prisoners"
                        + " are being left where they stood. Check jailing-config.yml.", NamedTextColor.YELLOW));
            }
            return;
        }

        PluginTeleport.perform(player, releasePoint);
    }

    @Override
    public @NotNull CompletableFuture<Void> saveAllSentences() {
        List<CompletableFuture<Void>> saves = new ArrayList<>();
        for (JailHistoryDaoImpl row : activeSentences.values()) {
            advance(row);
            saves.add(saveSentenceRow(row));
        }
        return CompletableFuture.allOf(saves.toArray(new CompletableFuture[0]));
    }

    @Override
    public void saveAllSentencesOnShutdown() {
        if (activeSentences.isEmpty()) {
            return;
        }

        // Only the three working columns change while a sentence is served, so a targeted UPDATE
        // by primary key is enough - and it runs on this thread, bypassing the scheduler the async
        // repository needs (unavailable during disable).
        String updateStatement = "UPDATE `jail_history` SET `remaining_ms` = ?, `checkpoint_at_epoch_ms` = ?, `serving` = ? WHERE `change_uuid` = ?";

        int flushed = 0;
        try {
            flushed = plugin.getMySQLManager().executeWithConnection(connection -> {
                int written = 0;
                try (java.sql.PreparedStatement statement = connection.prepareStatement(updateStatement)) {
                    for (JailHistoryDaoImpl row : activeSentences.values()) {
                        advance(row);
                        statement.setLong(1, row.getRemainingMs() == null ? 0L : row.getRemainingMs());
                        statement.setLong(2, row.getCheckpointAtEpochMs() == null ? System.currentTimeMillis() : row.getCheckpointAtEpochMs());
                        statement.setBoolean(3, Boolean.TRUE.equals(row.getServing()));
                        statement.setString(4, row.getChangeUuid().toString());
                        statement.addBatch();
                        written++;
                    }
                    statement.executeBatch();
                }
                return written;
            });
        } catch (Exception exception) {
            plugin.getComponentLogger().error(jailLog("Failed to flush jail sentences on shutdown: "
                    + exception.getMessage(), NamedTextColor.RED));
            return;
        }

        plugin.getComponentLogger().info(jailLog("Flushed " + flushed + " active sentence(s) on shutdown.", NamedTextColor.GREEN));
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
        var jailed = entry.processed();

        var region = entry.region();

        var officer = entry.officer();

        // An absent prisoner can be sentenced too: custody does not end because the suspect pulled
        // the plug. Everything that needs their body - the teleport - is deferred to their next
        // login, which delivers them to this region's teleport point and resumes the clock.
        boolean absent = !jailed.isOnline();

        // The dialog slider already floors at 1, but the public API must refuse this too: a
        // zero-length sentence expires on the next tick and zeroes the wanted level.
        if (sentenceMs <= 0) {
            officer.sendMessage(Component.text("Sentence length must be greater than zero.", NamedTextColor.RED));
            return JailResult.invalidSentence();
        }

        var isFugitive = this.fugitiveManager.isFugitive(jailed);

        // Only fugitives may be jailed while already sentenced (recapture).
        if (!isFugitive && getRemainingSentenceMs(jailed.getUniqueId()).orElse(0L) > 0L) {
            plugin.getJailNotificationService().notifyAlreadyJailed(officer, jailed.getName());
            return JailResult.alreadyJailed();
        }

        Optional<Location> teleportLocation = region.getTeleportFlagLocation();


        if(isFugitive){
            var solitaryRegion = findSolitaryConfinementForJail(region);
            if(solitaryRegion.isPresent()){
                teleportLocation = solitaryRegion.get().getTeleportFlagLocation();
            }else{
                officer.sendMessage(Component.text("No solitary confinement available for jail " + region.getIdentifier() + ", cannot jail fugitive " + jailed.getName(), NamedTextColor.RED));
                officer.sendMessage(Component.text("Contact staff for assistance", NamedTextColor.YELLOW));
                return JailResult.noRegionsAvailable();
            }
        }

        if (teleportLocation.isEmpty()) {
            officer.sendMessage(Component.text("No teleport location configured for jail " + region.getIdentifier(), NamedTextColor.RED));
            officer.sendMessage(Component.text("Contact staff for assistance", NamedTextColor.YELLOW));
            return JailResult.noTeleportLocation();
        }

        plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(jailed.getUniqueId())
                // recordJail fires PlayerJailedEvent, so it must run on the main thread: an uncached
                // record completes this future on a DB thread.
                .thenAccept(criminalRecord -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    var dto = criminalRecord.recordJail(
                            officer.getUniqueId().toString(),
                            reason != null ? reason : "N/A",
                            region.getIdentifier(),
                            sentenceMs,
                            null,
                            jailed,
                            region
                    );

                    jailHistoryDtos.add(dto);

                    // The persisted JAIL row is also the active sentence: same entity, one write path.
                    JailHistoryDaoImpl sentenceRow = JailHistoryDaoImpl
                            .builder()
                            .changeUuid(dto.changeUuid())
                            .eventType(dto.eventType().getId())
                            .actorIdentifier(dto.actorIdentifier())
                            .jailRegionIdentifier(dto.jailRegionIdentifier())
                            .metadata(dto.metadata())
                            .reason(dto.reason())
                            .sentenceLengthMs(dto.sentenceLengthMs())
                            .eventAtEpochMs(dto.eventAtEpochMs())
                            .criminalUniqueIdentifier(dto.criminalUniqueIdentifier())
                            .remainingMs(dto.remainingMs())
                            .checkpointAtEpochMs(dto.checkpointAtEpochMs())
                            .serving(dto.serving())
                            .build();

                    if (absent) {
                        // Sentenced in absentia: the clock must not run while they are gone. Their
                        // next login resumes it and teleports them to the facility.
                        sentenceRow.setServing(Boolean.FALSE);
                    }

                    // The new row supersedes any previous sentence (recapture overwrites).
                    activeSentences.put(jailed.getUniqueId(), sentenceRow);

                    jailHistoryDaoRepository.saveAsync(sentenceRow)
                            .exceptionally(ex -> {
                                plugin.getComponentLogger().error(jailLog("Failed to save the jail sentence row of "
                                        + jailed.getName() + "; keeping it in memory and retrying on autosave. Cause: "
                                        + ex.getMessage(), NamedTextColor.RED));
                                return null;
                            });
                }))
                .exceptionally(ex -> {
                    plugin.getComponentLogger().error(jailLog("Failed to record jailing of "
                            + jailed.getName() + ": " + ex.getMessage(), NamedTextColor.RED));
                    // The player is already teleported: the officer must know the sentence did not
                    // register so they can retry instead of assuming success.
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (officer.isOnline()) {
                            officer.sendMessage(Component.text("The sentence could not be recorded for "
                                    + jailed.getName() + ". Please jail them again.", NamedTextColor.RED));
                        }
                    });
                    return null;
                });


        plugin.getToolRegistry()
                .removeEffect(
                        jailed.getUniqueId(),
                        HandCuffsImp.class
                );

        if (!absent) {
            // The leash dies FIRST, synchronously: the registry removal above is async, and a
            // still-ticking leash would see the delivered prisoner far from the officer and snap
            // them right back out of the jail.
            HandCuffsImp.releaseLeash(jailed.getUniqueId());

            // Through the pass: the prisoner is still flagged processed and cuffed at this instant
            // (their cleanup is async), and the custody guards would refuse a bare teleport.
            PluginTeleport.perform(jailed, teleportLocation.get());
        }

        if (isFugitive) {
            // Recapture is the only place fugitive status is cleared.
            fugitiveManager.clearFugitive(jailed);
        }

        return JailResult.success(region);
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
