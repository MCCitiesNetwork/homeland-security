package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.bukkit.plugin.Plugin;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.config.PluginSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.solved.InvestigationSolvedWantedListener;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryEntity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;

/**
 * Runs {@link CaseAudit} over every case in play: finds the wanted points that no longer hold, and
 * voids them when asked to.
 * <p>
 * Finding changes nothing. It reads every point filed under a case in one query, judges each case
 * off the main thread, leaves out the points that are already off the record, and writes what is
 * left to the report file in the plugin's folder, named by {@code audit.report-file} in config.yml.
 * <p>
 * Applying voids what was found, through {@link RecordVoider}: a case the rule names nobody for is
 * voided whole, and a point nobody is held to is voided on its own. So each one is in the Voided
 * list to review, and can be reinstated. One void runs at a time, as the voider requires, each
 * started on the main thread once the one before has finished.
 */
public final class CaseAuditor {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig;
    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull Supplier<PluginSettings> pluginSettings;
    private final @NotNull Supplier<HomelandDatabase> homelandDatabase;
    private final @NotNull Supplier<Optional<RecordVoider>> findRecordVoider;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull AtomicBoolean running = new AtomicBoolean();

    /** @param plugin kept whole: this hops to the main thread, and reads managers built after it */
    public CaseAuditor(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig,
            @NotNull Supplier<InvestigationManager> investigationManager, @NotNull Supplier<PluginSettings> pluginSettings,
            @NotNull Supplier<HomelandDatabase> homelandDatabase, @NotNull Supplier<Optional<RecordVoider>> findRecordVoider,
            @NotNull Supplier<PlayerRecordManager> playerRecordManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.investigationLifecycleConfig = investigationLifecycleConfig;
        this.investigationManager = investigationManager;
        this.pluginSettings = pluginSettings;
        this.homelandDatabase = homelandDatabase;
        this.findRecordVoider = findRecordVoider;
        this.playerRecordManager = playerRecordManager;
    }

    /**
     * One case with something to void.
     *
     * @param investigation the case
     * @param finding       what no longer holds
     * @param points        each wanted point the finding clears, and whose it is. By point, not by
     *                      player: a case solved, reopened and solved again leaves a player two
     */
    public record Found(@NotNull MurderInvestigation investigation, @NotNull CaseAudit.Finding finding,
                        @NotNull Map<UUID, UUID> points) {
    }

    /**
     * @param judged  how many cases were judged
     * @param found   the cases with something to void
     * @param settled wanted points nobody is held to that are already off the record, and so left out
     * @param report  where the list was written
     */
    public record Report(int judged, @NotNull List<Found> found, int settled, @NotNull Path report) {

        public long casesToVoid() {
            return found.stream().filter(one -> one.finding().action() == CaseAudit.Action.VOID_CASE).count();
        }

        public long pointsToVoid() {
            return chargePoints(found);
        }
    }

    /**
     * @param cases      cases voided whole
     * @param points     points voided on their own
     * @param notCleared voids that were written but whose records were not cleared, each logged.
     *                   They are in the Voided list, and are cleared again from there
     * @param failed     voids that were refused or failed, each logged
     */
    public record Applied(int cases, int points, int notCleared, int failed) {
    }

    /** How an apply has gone so far. Counted one void at a time, each after the one before has ended. */
    private static final class Tally {
        private int cases;
        private int points;
        private int notCleared;
        private int failed;
    }

    /** Whether an apply is under way. */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * Judges every case in play and writes the report. Main thread; completes on the main thread.
     *
     * @throws IllegalStateException when the rule cannot be read yet
     */
    public @NotNull CompletableFuture<Report> find() {
        AttributionRule current = AttributionRules.from(investigationLifecycleConfig);
        // Copied here, on the main thread, which owns the cases: each case's list of hits is taken
        // now, so a hit that lands meanwhile is not judged. The hits themselves are shared, and the
        // marks the main thread may still set on one are volatile (RecordedAttack).
        List<Snapshot> cases = investigationManager.get().getInvestigationsByType(MurderInvestigation.class).stream()
                .map(CaseAuditor::snapshot)
                .toList();
        Path report = plugin.getDataFolder().toPath().resolve(pluginSettings.get().audit().reportFileName());

        Map<UUID, Snapshot> statuses = new HashMap<>();
        cases.forEach(one -> statuses.put(one.id(), one));

        return homelandDatabase.get()
                .query(WantedLevelHistoryMapper.class, WantedLevelHistoryMapper::selectFiledUnderCases)
                .thenCompose(rows -> judgeOn(offMainThread(), cases, rows, current))
                .thenComposeAsync(found -> withoutSettled(cases.size(), found, report), mainThread())
                .thenApplyAsync(written -> {
                    write(written.report(), written.found(), statuses);
                    return written;
                }, offMainThread())
                // Back to the main thread, where the caller answers the player.
                .thenApplyAsync(written -> written, mainThread());
    }

    /**
     * Leaves out the points that are already off the record, by asking the voider what it asks
     * before it voids one. Counted from the table alone, a point an admin had cleared was listed,
     * and then refused when the audit was applied.
     * <p>
     * Main thread. With voiding not ready, nothing is left out: the list is then the table's.
     */
    private @NotNull CompletableFuture<Report> withoutSettled(int judged, @NotNull List<Found> found, @NotNull Path report) {
        Optional<RecordVoider> voiderFound = findRecordVoider.get();
        if (voiderFound.isEmpty()) {
            return CompletableFuture.completedFuture(new Report(judged, found, 0, report));
        }
        RecordVoider voider = voiderFound.orElseThrow();

        Map<UUID, CompletableFuture<CriminalRecord>> records = new HashMap<>();
        for (Found one : found) {
            if (one.finding().action() == CaseAudit.Action.VOID_CHARGES) {
                // A record that will not load is read as null; see stillOnRecord.
                one.points().values().forEach(player -> records.computeIfAbsent(player,
                        id -> playerRecordManager.get().getOrCreateCriminalRecord(id)
                                .handle((record, _) -> record)));
            }
        }

        return CompletableFuture.allOf(records.values().toArray(CompletableFuture[]::new)).thenApplyAsync(_ -> {
            Map<UUID, CriminalRecord> loaded = new HashMap<>();
            records.forEach((player, record) -> loaded.put(player, record.join()));
            return standing(judged, found, loaded,
                    (record, point) -> voider.previewCharge(record, point).isPresent(), report);
        }, mainThread());
    }

    /**
     * The report, less the points already off the record.
     *
     * @param records   each player's record, or null for one that would not load
     * @param onRecord  whether a point is still on a player's record
     */
    static @NotNull Report standing(int judged, @NotNull List<Found> found, @NotNull Map<UUID, CriminalRecord> records,
            @NotNull BiPredicate<CriminalRecord, UUID> onRecord, @NotNull Path report) {
        List<Found> standing = found.stream()
                .map(one -> stillOnRecord(one, records, onRecord))
                .flatMap(Optional::stream)
                .toList();
        long settled = chargePoints(found) - chargePoints(standing);
        return new Report(judged, standing, Math.toIntExact(settled), report);
    }

    /**
     * What is left of one finding once the points already off the record are left out, or nothing
     * when none is left. A case voided whole is left as it is.
     */
    static @NotNull Optional<Found> stillOnRecord(@NotNull Found one, @NotNull Map<UUID, CriminalRecord> records,
            @NotNull BiPredicate<CriminalRecord, UUID> onRecord) {
        if (one.finding().action() != CaseAudit.Action.VOID_CHARGES) {
            return Optional.of(one);
        }
        // A record that would not load keeps its point on the list, and applying the audit reports
        // it then, where one failed load would have ended the run.
        Map<UUID, UUID> kept = new HashMap<>();
        one.points().forEach((point, player) -> {
            CriminalRecord record = records.get(player);
            if (record == null || onRecord.test(record, point)) {
                kept.put(point, player);
            }
        });
        if (kept.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Found(one.investigation(),
                new CaseAudit.Finding(CaseAudit.Action.VOID_CHARGES, Set.copyOf(kept.values())),
                Map.copyOf(kept)));
    }

    /** How many points the findings void on their own. */
    static long chargePoints(@NotNull List<Found> found) {
        return found.stream().filter(one -> one.finding().action() == CaseAudit.Action.VOID_CHARGES)
                .mapToLong(one -> one.points().size()).sum();
    }

    /**
     * Finds, then voids what was found, one after another. Main thread; completes on the main
     * thread. Refused when an apply is already under way.
     *
     * @param by     who is applying it, recorded on every void
     * @param reason the reason each void carries
     * @throws IllegalStateException when an apply is already under way, or voiding is not ready
     */
    public @NotNull CompletableFuture<Applied> apply(@NotNull Player by, @NotNull String reason) {
        RecordVoider voider = findRecordVoider.get()
                .orElseThrow(() -> new IllegalStateException("Voiding is not ready yet."));
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("An audit is already being applied.");
        }

        Tally done = new Tally();
        CompletableFuture<Applied> applied;
        try {
            applied = find()
                    .thenCompose(report -> oneAfterAnother(report.found().stream()
                            .flatMap(found -> voidsFor(found, by, reason, voider, done).stream())
                            .toList()))
                    .thenApply(_ -> new Applied(done.cases, done.points, done.notCleared, done.failed));
        } catch (RuntimeException notStarted) {
            running.set(false);
            throw notStarted;
        }
        return applied.whenComplete((_, _) -> running.set(false)).thenApplyAsync(result -> result, mainThread());
    }

    /** The voids one finding needs: its case whole, or each of its points on its own. */
    private @NotNull List<Supplier<CompletableFuture<Void>>> voidsFor(@NotNull Found found, @NotNull Player by,
            @NotNull String reason, @NotNull RecordVoider voider, @NotNull Tally done) {
        if (found.finding().action() == CaseAudit.Action.VOID_CASE) {
            MurderInvestigation investigation = found.investigation();
            return List.of(() -> counted(done, () -> done.cases++, "case " + investigation.uniqueIdentifier(),
                    () -> voider.voidCase(by, investigation, reason)));
        }
        return found.points().entrySet().stream()
                .<Supplier<CompletableFuture<Void>>>map(point -> () -> counted(done, () -> done.points++,
                        "wanted point " + point.getKey(),
                        () -> voidPoint(by, point.getValue(), point.getKey(), reason, voider)))
                .toList();
    }

    /** Voids one point on a player's record, once the record has loaded. */
    private @NotNull CompletableFuture<RecordVoider.Result> voidPoint(@NotNull Player by, @NotNull UUID player,
            @NotNull UUID point, @NotNull String reason, @NotNull RecordVoider voider) {
        return playerRecordManager.get().getOrCreateCriminalRecord(player)
                .thenComposeAsync(record -> voider.voidCharge(by, record, point, reason), mainThread());
    }

    /** Starts each step once the one before it has finished, the first at once. */
    static @NotNull CompletableFuture<Void> oneAfterAnother(@NotNull List<Supplier<CompletableFuture<Void>>> steps) {
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (Supplier<CompletableFuture<Void>> step : steps) {
            chain = chain.thenCompose(_ -> step.get());
        }
        return chain;
    }

    /**
     * Runs one void on the main thread and counts how it ended. A void that is refused or fails is
     * logged and counted, and the ones after it still run.
     */
    private @NotNull CompletableFuture<Void> counted(@NotNull Tally done, @NotNull Runnable voided, @NotNull String what,
            @NotNull Supplier<CompletableFuture<RecordVoider.Result>> action) {
        return CompletableFuture.supplyAsync(action, mainThread())
                .thenCompose(started -> started)
                .handle((result, failure) -> {
                    if (failure != null) {
                        done.failed++;
                        StyledLog.entry("Audit", "Could not void what the audit found")
                                .field("what", what)
                                .warn(logger, Failures.unwrap(failure));
                    } else {
                        switch (result) {
                            case RecordVoider.Result.NotCleared notCleared -> notCleared(done, what, notCleared.eraseFailure());
                            case RecordVoider.Result.NotMarked notMarked -> notCleared(done, what, notMarked.eraseFailure());
                            case RecordVoider.Result.Cleared _ -> voided.run();
                        }
                    }
                    return null;
                });
    }

    /**
     * The void is written and listed, but the point is still on the record: a void is not done until
     * its records are cleared, so it is not counted as one.
     */
    private void notCleared(@NotNull Tally done, @NotNull String what, @NotNull Throwable eraseFailure) {
        done.notCleared++;
        StyledLog.entry("Audit", "Voided, but the records were not cleared; clear them from the Voided list")
                .field("what", what)
                .warn(logger, Failures.unwrap(eraseFailure));
    }

    /**
     * What judging needs of one case, copied on the main thread: its fight as a copy of its own, the
     * victim, and the status the report prints. The fight's lists are copies; its hits are the live
     * ones, whose marks are volatile. The case itself is kept only to be handed on in the result, and
     * is not read off the main thread.
     */
    record Snapshot(@NotNull MurderInvestigation investigation, @NotNull UUID id, @NotNull UUID victim,
                    @NotNull FightDto fight, @NotNull String status) {
    }

    /** Copies one case. Main thread. */
    static @NotNull Snapshot snapshot(@NotNull MurderInvestigation investigation) {
        FightDto live = investigation.fight();
        FightDtoImp copy = new FightDtoImp(live.fightStart(), live.fightEnd(), live.attacks(),
                live.involvedPlayers(), live.fightUniqueIdentifier());
        live.stepInNotices().forEach(copy::addStepInNotice);
        return new Snapshot(investigation, investigation.uniqueIdentifier(),
                investigation.victim().uniqueIdentifier(), copy, investigation.status().toString());
    }

    /** Judges on the given executor, never on the thread that finished the query. */
    static @NotNull CompletableFuture<List<Found>> judgeOn(@NotNull Executor executor, @NotNull List<Snapshot> cases,
            @NotNull List<WantedLevelHistoryEntity> rows, @NotNull AttributionRule current) {
        return CompletableFuture.supplyAsync(() -> judge(cases, rows, current), executor);
    }

    private static @NotNull List<Found> judge(@NotNull List<Snapshot> cases,
            @NotNull List<WantedLevelHistoryEntity> rows, @NotNull AttributionRule current) {
        Map<UUID, List<WantedLevelHistoryEntity>> pointsByCase = pointsByCase(rows);
        // Each case as the second look reads it, made once, so a case is its neighbours' neighbour by
        // identity, and indexed once by its death.
        Map<UUID, SplitCases.StoredCase> stored = new HashMap<>();
        cases.forEach(one -> stored.put(one.id(), new SplitCases.StoredCase(one.fight(), one.victim())));
        NavigableMap<Long, List<SplitCases.StoredCase>> byDeath = SplitCases.byDeath(stored.values());
        return cases.stream()
                .map(one -> judgeCase(one, pointsByCase.getOrDefault(one.id(), List.of()), current,
                        Objects.requireNonNull(stored.get(one.id()), "every case was stored"), byDeath))
                .flatMap(Optional::stream)
                .toList();
    }

    /** What no longer holds in one case, given the points still filed under it; nothing when all of it does. */
    private static @NotNull Optional<Found> judgeCase(@NotNull Snapshot one,
            @NotNull List<WantedLevelHistoryEntity> points, @NotNull AttributionRule current,
            @NotNull SplitCases.StoredCase asStored, @NotNull NavigableMap<Long, List<SplitCases.StoredCase>> byDeath) {
        // A point a person filed under this case is their decision, and the audit leaves the
        // whole case to it: a reviewer who reinstated what the audit voided re-files the points
        // under their own name, and judged again they would be voided again, every run.
        if (points.stream().anyMatch(point -> !isTheAwards(point))) {
            return Optional.empty();
        }
        Map<UUID, AttributionRule> charged = new HashMap<>();
        Map<UUID, List<UUID>> pointsOf = new HashMap<>();
        for (WantedLevelHistoryEntity point : points) {
            charged.put(point.criminalUniqueIdentifier(), filedUnder(point, current));
            pointsOf.computeIfAbsent(point.criminalUniqueIdentifier(), _ -> new ArrayList<>()).add(point.changeUuid());
        }
        // A case stored before 2.0.0 is read with the cases just before it as well, which the jar of
        // the time split it from. Its neighbours are found only when a point needs a second look, as
        // far back as any rule a point here is judged by reaches: a lull of its window, or a step-in
        // its grace after the death before.
        long reach = SplitCases.reach(charged.values(), current);
        Supplier<List<SplitCases.StoredCase>> neighbours = memoized(() -> SplitCases.neighbours(asStored, byDeath, reach));
        return CaseAudit.judge(one.fight(), one.victim(), charged, current,
                        (player, rule) -> asStored.storedBeforeLives() && SplitCases.cleared(asStored, player, rule, neighbours.get(), byDeath,
                                // The hits were written by this server, in its own zone.
                                ZoneId.systemDefault()))
                .map(finding -> {
                    Map<UUID, UUID> cleared = new HashMap<>();
                    finding.cleared().forEach(player ->
                            pointsOf.getOrDefault(player, List.of()).forEach(point -> cleared.put(point, player)));
                    return new Found(one.investigation(), finding, Map.copyOf(cleared));
                });
    }

    /** The value, worked out the first time it is asked for. One thread. */
    private static <T> @NotNull Supplier<T> memoized(@NotNull Supplier<T> compute) {
        List<T> once = new ArrayList<>(1);
        return () -> {
            if (once.isEmpty()) {
                once.add(compute.get());
            }
            return once.getFirst();
        };
    }

    /**
     * Whether the award for a solved case filed this point. Only those were judged by a rule, so
     * only those can be judged again.
     */
    static boolean isTheAwards(@NotNull WantedLevelHistoryEntity point) {
        return InvestigationSolvedWantedListener.SOLVED_ACTOR.equals(point.actorIdentifier());
    }

    /** The points still on record, by case: what was filed, less what a later entry took back. */
    static @NotNull Map<UUID, List<WantedLevelHistoryEntity>> pointsByCase(@NotNull List<WantedLevelHistoryEntity> rows) {
        Set<UUID> takenBack = new HashSet<>();
        for (WantedLevelHistoryEntity row : rows) {
            if (row.removesChangeUuid() != null) {
                takenBack.add(row.removesChangeUuid());
            }
        }
        Map<UUID, List<WantedLevelHistoryEntity>> byCase = new HashMap<>();
        for (WantedLevelHistoryEntity row : rows) {
            if (row.newWantedLevel() > row.previousWantedLevel() && !takenBack.contains(row.changeUuid())) {
                byCase.computeIfAbsent(row.investigationUniqueIdentifier(), _ -> new ArrayList<>()).add(row);
            }
        }
        return byCase;
    }

    /** The rule a point was filed under, or the rule as it stands for a point that carries none. A point that
     * carries a rule but no grace, filed before V14, is judged with the grace as it stands. */
    static @NotNull AttributionRule filedUnder(@NotNull WantedLevelHistoryEntity point, @NotNull AttributionRule current) {
        return point.judgement()
                .map(judged -> AttributionRule.of(judged, current))
                .orElse(current);
    }

    /** One line a case, for whoever reads the report before applying it. Ids, as a log has them. */
    private static void write(@NotNull Path report, @NotNull List<Found> found, @NotNull Map<UUID, Snapshot> statuses) {
        List<String> lines = new ArrayList<>();
        lines.add("action\tcase\tcase id\tstatus\tvictim\tplayers cleared");
        for (Found one : found) {
            UUID id = one.investigation().uniqueIdentifier();
            Snapshot copy = Objects.requireNonNull(statuses.get(id), "a finding is of a case that was copied");
            lines.add(one.finding().action() + "\t" + CaseReference.of(id)
                    + "\t" + id
                    + "\t" + copy.status()
                    + "\t" + copy.victim()
                    + "\t" + String.join(",", one.finding().cleared().stream().map(UUID::toString).sorted().toList()));
        }
        try {
            Files.createDirectories(report.getParent());
            Files.write(report, lines);
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    /** A thread of its own for the report: a file is not written on the main thread. */
    private static @NotNull Executor offMainThread() {
        return task -> Thread.ofVirtual().start(task);
    }

    /** The main thread, for as long as the plugin is running. */
    private @NotNull Executor mainThread() {
        return task -> {
            if (plugin.isEnabled()) {
                plugin.getServer().getScheduler().runTask(plugin, task);
            }
        };
    }
}
