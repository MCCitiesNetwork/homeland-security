package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebts;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.service.PermissionService;
import net.democracycraft.homelandSecurity.internal.data.config.game.PermissionsConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.PlayerRecordManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingManagerImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.WantedLevelHistoryDaoRepository;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Takes a deleted case, or a deleted charge, off the criminal records it touched, as if the crime
 * never happened.
 * <p>
 * {@link CaseRecordErasure} decides what goes; this carries it out, in memory and in the database,
 * without a ledger row, an event or a message. The normal paths - a charge removal, a release - each
 * write a row recording that something was taken back and announce it, and a deleted crime has
 * nothing to take back.
 * <p>
 * What it cannot reach, it does not pretend to: payouts already made and Discord posts already sent
 * stay where they went. Fines are the exception, because the player paid them: what is still owed
 * for the erased charges is cancelled, and what was already collected is paid back by the government
 * that received it.
 */
public final class CaseRecordEraser {

    private final @NotNull Plugin plugin;
    private final @NotNull PlayerRecordManagerImp records;
    private final @NotNull JailingManagerImp jailing;
    private final @NotNull WantedLevelHistoryDaoRepository wantedHistory;
    private final @NotNull Supplier<JailConfirmMenuSettings> jailConfirmMenu;
    private final @NotNull Supplier<PermissionsConfig> permissions;
    private final @NotNull PermissionService permissionService;
    private final @NotNull Supplier<FineDebts> fineDebts;

    public CaseRecordEraser(
            @NotNull Plugin plugin,
            @NotNull PlayerRecordManagerImp records,
            @NotNull JailingManagerImp jailing,
            @NotNull WantedLevelHistoryDaoRepository wantedHistory,
            @NotNull Supplier<JailConfirmMenuSettings> jailConfirmMenu,
            @NotNull Supplier<PermissionsConfig> permissions,
            @NotNull PermissionService permissionService,
            @NotNull Supplier<FineDebts> fineDebts
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.records = Objects.requireNonNull(records, "records");
        this.jailing = Objects.requireNonNull(jailing, "jailing");
        this.wantedHistory = Objects.requireNonNull(wantedHistory, "wantedHistory");
        this.jailConfirmMenu = Objects.requireNonNull(jailConfirmMenu, "jailConfirmMenu");
        this.permissions = Objects.requireNonNull(permissions, "permissions");
        this.permissionService = Objects.requireNonNull(permissionService, "permissionService");
        this.fineDebts = Objects.requireNonNull(fineDebts, "fineDebts");
    }

    /**
     * Builds the eraser from the running plugin.
     *
     * @return the eraser, or empty while records, jailing or the database are not up
     */
    public static @NotNull Optional<CaseRecordEraser> of(@NotNull HomelandSecurity plugin) {
        try {
            if (!(plugin.getPlayerRecordManager() instanceof PlayerRecordManagerImp records)
                    || !(plugin.getJailingManager() instanceof JailingManagerImp jailing)) {
                return Optional.empty();
            }
            return Optional.of(new CaseRecordEraser(
                    plugin,
                    records,
                    jailing,
                    plugin.getDatabaseBootstrap().getWantedLevelHistoryDaoRepository(),
                    () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig(),
                    plugin::getPermissionsConfig,
                    plugin.getPermissionService(),
                    plugin::getFineDebts));
        } catch (IllegalStateException notReady) {
            return Optional.empty();
        }
    }

    /**
     * What an erasure would take off the records it touches.
     *
     * @param plans    one plan per record touched
     * @param released how many players would be released from a sentence on the spot
     */
    public record Preview(@NotNull List<CaseRecordErasure.Plan> plans, int released) {

        public Preview {
            plans = List.copyOf(plans);
        }

        public boolean isEmpty() {
            return plans.isEmpty();
        }

        public int charges() {
            return plans.stream().mapToInt(CaseRecordErasure.Plan::chargesDeleted).sum();
        }

        public int jailings() {
            return plans.stream().mapToInt(CaseRecordErasure.Plan::jailingsDeleted).sum();
        }

        /** The most in fines the erasure can cancel or refund, in cents. */
        public long fineCents() {
            return plans.stream().mapToLong(CaseRecordErasure.Plan::fineCentsCancelled).sum();
        }
    }

    /**
     * What an erasure took off the records it touched.
     *
     * @param charges  wanted charges erased
     * @param jailings jailings erased
     * @param released players released from a sentence
     * @param kept     jailings kept because they also answered for other charges
     */
    public record Outcome(int charges, int jailings, int released, @NotNull List<KeptJailingReport> kept) {

        public Outcome {
            kept = List.copyOf(kept);
        }
    }

    /**
     * A jailing kept and amended.
     *
     * @param player          whose jailing
     * @param jailedAtEpochMs when it happened
     * @param minutesRemoved  minutes taken off its sentence
     * @param reasonsNotFound how many of the erased charges' reasons were not in its reason word for word
     */
    public record KeptJailingReport(@NotNull UUID player, long jailedAtEpochMs, long minutesRemoved, int reasonsNotFound) {
    }

    /**
     * Works out what deleting the case would take, changing nothing. Completes on the main thread.
     *
     * @param caseId       the case
     * @param perpetrators who the case names; anybody else carrying one of its charges is found too
     */
    public @NotNull CompletableFuture<Preview> preview(@NotNull UUID caseId, @NotNull Collection<UUID> perpetrators) {
        return onMainThread(affectedRecords(caseId, perpetrators), loaded -> {
            List<CaseRecordErasure.Plan> plans = new ArrayList<>();
            int released = 0;
            for (CriminalRecord record : loaded) {
                CaseRecordErasure.Plan plan = caseplan(caseId, record);
                if (plan.isEmpty()) {
                    continue;
                }
                plans.add(plan);
                if (wouldEndRunningSentence(plan)) {
                    released++;
                }
            }
            return new Preview(plans, released);
        });
    }

    /**
     * Takes the case off every record it touched. Completes on the main thread.
     *
     * @param caseId       the case
     * @param perpetrators who the case names; anybody else carrying one of its charges is found too
     */
    public @NotNull CompletableFuture<Outcome> erase(@NotNull UUID caseId, @NotNull Collection<UUID> perpetrators) {
        return onMainThread(affectedRecords(caseId, perpetrators), loaded -> {
            Tally tally = new Tally();
            for (CriminalRecord record : loaded) {
                apply(record, caseplan(caseId, record), tally);
            }
            return tally.outcome();
        });
    }

    /**
     * Works out what deleting one charge would take, changing nothing. Must be called on the main
     * thread.
     *
     * @param record     the record the charge is on
     * @param chargeUuid the charge
     */
    public @NotNull Preview previewCharge(@NotNull CriminalRecord record, @NotNull UUID chargeUuid) {
        CaseRecordErasure.Plan plan = chargePlan(record, chargeUuid);
        if (plan.isEmpty()) {
            return new Preview(List.of(), 0);
        }
        return new Preview(List.of(plan), wouldEndRunningSentence(plan) ? 1 : 0);
    }

    /**
     * Deletes one charge as if it had never been filed, with whatever it alone led to. Must be called
     * on the main thread.
     *
     * @param record     the record the charge is on
     * @param chargeUuid the charge
     */
    public @NotNull Outcome eraseCharge(@NotNull CriminalRecord record, @NotNull UUID chargeUuid) {
        Tally tally = new Tally();
        apply(record, chargePlan(record, chargeUuid), tally);
        return tally.outcome();
    }

    /** Running totals across the records an erasure touches. */
    private static final class Tally {
        private int charges;
        private int jailings;
        private int released;
        private final List<KeptJailingReport> kept = new ArrayList<>();

        private @NotNull Outcome outcome() {
            return new Outcome(charges, jailings, released, kept);
        }
    }

    /** Carries one plan out on one record. Main thread: a quiet release teleports. */
    private void apply(@NotNull CriminalRecord record, @NotNull CaseRecordErasure.Plan plan, @NotNull Tally tally) {
        if (plan.isEmpty() || !(record instanceof CriminalRecordImp recordImp)) {
            return;
        }

        UUID player = plan.criminal();
        int levelBefore = record.getWantedLevel();

        recordImp.eraseWantedEntries(plan.wantedEntriesToDelete(), plan.wantedPointsToRemove());
        recordImp.eraseJailEntries(plan.jailEntriesToDelete());
        records.eraseWantedHistoryEntries(player, plan.wantedEntriesToDelete())
                .exceptionally(ex -> logFailure("wanted history of " + player, ex));
        if (jailing.eraseJailEntries(player, plan.jailEntriesToDelete())) {
            tally.released++;
        }

        for (CaseRecordErasure.KeptJailing keptJailing : plan.keptJailings()) {
            JailHistoryDto jailed = keptJailing.jailing();
            CaseRecordErasure.StrippedReason stripped = jailed.reason() == null
                    ? new CaseRecordErasure.StrippedReason("", 0)
                    : CaseRecordErasure.stripReasons(jailed.reason(), keptJailing.reasonsToStrip(), reasonSeparator());

            Optional<JailingManagerImp.AmendedJailing> amended = jailing.amendJailing(
                    player,
                    jailed.changeUuid(),
                    jailed.reason() == null ? null : stripped.reason(),
                    keptJailing.minutesToRemove());
            amended.ifPresent(result -> recordImp.replaceJailEntry(result.jailing()));
            if (amended.map(JailingManagerImp.AmendedJailing::released).orElse(false)) {
                tally.released++;
            }

            tally.kept.add(new KeptJailingReport(player, jailed.eventAtEpochMs(),
                    keptJailing.minutesToRemove(), stripped.notFound()));
        }

        records.saveCriminalRecord(record)
                .exceptionally(ex -> logFailure("wanted level of " + player, ex));

        eraseFines(plan);

        // No event fired, so the wanted groups do not follow the level on their own.
        if (levelBefore > 0 && record.getWantedLevel() == 0) {
            removeWantedGroups(player);
        }

        tally.charges += plan.chargesDeleted();
        tally.jailings += plan.jailingsDeleted();
    }

    /**
     * Cancels the fines a plan's erased charges were levied, refunding what was already paid.
     * <p>
     * A jailing erased whole takes its whole fine with it, and so does each recapture inside it. A
     * jailing kept loses only the erased charges' share of its fine.
     */
    private void eraseFines(@NotNull CaseRecordErasure.Plan plan) {
        Map<UUID, Long> shares = new HashMap<>();
        for (UUID jailEntry : plan.jailEntriesToDelete()) {
            shares.put(jailEntry, FineDebts.WHOLE_DEBT);
        }
        for (CaseRecordErasure.KeptJailing kept : plan.keptJailings()) {
            if (kept.fineCentsToRemove() > 0L) {
                shares.put(kept.jailing().changeUuid(), kept.fineCentsToRemove());
            }
        }
        if (shares.isEmpty()) {
            return;
        }

        try {
            fineDebts.get().eraseShares(plan.criminal(), shares, "Refund of a fine for an erased charge");
        } catch (IllegalStateException notReady) {
            StyledLog.warn(plugin.getComponentLogger(), Component.text("The fines of " + plan.criminal()
                    + " for the erased charges were not cancelled: fines were not loaded yet.", NamedTextColor.RED));
        }
    }

    /**
     * Everybody the case can have left something on: who it names, and anybody carrying a wanted
     * entry with its id - a removal filed against somebody the case no longer names, say.
     */
    private @NotNull CompletableFuture<List<CriminalRecord>> affectedRecords(
            @NotNull UUID caseId,
            @NotNull Collection<UUID> perpetrators
    ) {
        return wantedHistory.findByInvestigationUniqueIdentifierAsync(caseId).thenCompose(rows -> {
            Set<UUID> players = new LinkedHashSet<>(perpetrators);
            rows.forEach(row -> players.add(row.getCriminalUniqueIdentifier()));

            List<CompletableFuture<Optional<CriminalRecord>>> lookups = players.stream()
                    .map(records::findCriminalRecord)
                    .toList();
            return CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))
                    .thenApply(_ -> lookups.stream()
                            .map(CompletableFuture::join)
                            .flatMap(Optional::stream)
                            .toList());
        });
    }

    private @NotNull CaseRecordErasure.Plan caseplan(@NotNull UUID caseId, @NotNull CriminalRecord record) {
        UUID player = record.getOwnerUniqueIdentifier();
        return CaseRecordErasure.plan(caseId, player, record.getWantedLevelHistory(), jailHistoryOf(player));
    }

    private @NotNull CaseRecordErasure.Plan chargePlan(@NotNull CriminalRecord record, @NotNull UUID chargeUuid) {
        UUID player = record.getOwnerUniqueIdentifier();
        return CaseRecordErasure.planForCharges(Set.of(chargeUuid), player, record.getWantedLevelHistory(), jailHistoryOf(player));
    }

    /**
     * The jailing manager's list rather than the record's copy: it is the one every jailing, release
     * and recapture is appended to, and the one the rows are loaded into.
     */
    private @NotNull List<JailHistoryDto> jailHistoryOf(@NotNull UUID player) {
        return jailing.getJailHistoryDtos().stream()
                .filter(dto -> dto.criminalUniqueIdentifier().equals(player))
                .toList();
    }

    private boolean wouldEndRunningSentence(@NotNull CaseRecordErasure.Plan plan) {
        var active = jailing.getActiveSentence(plan.criminal());
        if (active.isEmpty()) {
            return false;
        }
        UUID running = active.get().getChangeUuid();
        if (plan.jailEntriesToDelete().contains(running)) {
            return true;
        }
        long remainingMs = jailing.getRemainingSentenceMs(plan.criminal()).orElse(0L);
        return plan.keptJailings().stream().anyMatch(kept -> kept.jailing().changeUuid().equals(running)
                && TimeUnit.MINUTES.toMillis(kept.minutesToRemove()) >= remainingMs);
    }

    /** What the jail dialog put between reasons, with the same fallback it uses. */
    private @NotNull String reasonSeparator() {
        try {
            String separator = jailConfirmMenu.get().wantedReasonsSeparator();
            return separator == null || separator.isBlank() ? ", " : separator;
        } catch (IllegalStateException notLoadedYet) {
            return ", ";
        }
    }

    private void removeWantedGroups(@NotNull UUID player) {
        List<String> groups;
        try {
            groups = permissions.get().getWantedGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (!groups.isEmpty()) {
            permissionService.removeFromGroups(player, groups);
        }
    }

    private <T> @NotNull CompletableFuture<T> onMainThread(
            @NotNull CompletableFuture<List<CriminalRecord>> loaded,
            @NotNull Function<List<CriminalRecord>, T> work
    ) {
        CompletableFuture<T> result = new CompletableFuture<>();
        loaded.whenComplete((recordsLoaded, throwable) -> {
            if (throwable != null) {
                result.completeExceptionally(throwable);
                return;
            }
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                try {
                    result.complete(work.apply(recordsLoaded));
                } catch (RuntimeException failure) {
                    result.completeExceptionally(failure);
                }
            });
        });
        return result;
    }

    private @Nullable Void logFailure(@NotNull String what, @NotNull Throwable throwable) {
        StyledLog.warn(plugin.getComponentLogger(), Component.text(
                "Failed to erase the " + what + ": " + throwable.getMessage(), NamedTextColor.RED));
        return null;
    }
}
