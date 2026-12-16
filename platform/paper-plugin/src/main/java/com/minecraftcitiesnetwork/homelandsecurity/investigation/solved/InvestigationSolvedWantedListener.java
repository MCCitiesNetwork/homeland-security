package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatusChangeEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;

/**
 * Awards wanted levels to every perpetrator when an investigation is solved, each award a charge
 * carrying {@code sentence-minutes-per-solved-case} of jail time, or
 * {@code sentence-minutes-per-solved-pet-case} when the victim was somebody's pet.
 * <p>
 * The award goes through {@link com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord#recordWantedLevelChange},
 * the single wanted-mutation entry point (shared with the admin wanted command), so the history
 * entry and the {@code WantedLevelChangedEvent} always come from one place. The mutation runs on
 * the main thread because that event is a synchronous Bukkit event.
 * <p>
 * Awarded once per case per perpetrator: re-solving a reopened investigation is deduplicated
 * against the record's wanted history by investigation UUID.
 * <p>
 * Self-defence waives a perpetrator's award without touching anyone else's: a survivor is not
 * wanted for the death of the player who attacked them first, and a third party who opened on the
 * victim earlier in the same exchange still is.
 */
public final class InvestigationSolvedWantedListener implements Listener {

    /** Who files the point for a solved case. The audit judges these, and only these, again. */
    public static final @NotNull String SOLVED_ACTOR = PlayerNames.SYSTEM_ACTOR_PREFIX + "case-solved";

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;

    public InvestigationSolvedWantedListener(@NotNull Plugin plugin, @NotNull Logger logger,
            @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig,
            @NotNull Supplier<PlayerRecordManager> playerRecordManager) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.investigationLifecycleConfig = investigationLifecycleConfig;
        this.playerRecordManager = playerRecordManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInvestigationStatusChange(@NotNull InvestigationStatusChangeEvent event) {
        if (event.newStatus() != InvestigationStatus.SOLVED
                || event.oldStatus() == InvestigationStatus.SOLVED) {
            return;
        }

        Investigation<?, ?> investigation = event.investigation();

        int award = wantedAwardPerSolvedCase();
        if (award <= 0) {
            return;
        }
        int sentenceMinutes = sentenceMinutesForSolvedCase(isPetCase(investigation));
        long fineCents = Cents.of(finePerSolvedCasePoint() * award);

        UUID investigationId = investigation.uniqueIdentifier();

        // The case names itself - "Murder of Steve" - so the point reads as the crime it was given
        // for rather than as the process that filed it. Resolved now, because the reason is stored
        // and the case may be gone by the time anyone reads the record.
        String reason = wantedAwardReason(InvestigationTitles.display(investigation.title()));

        // Kept on each point, so it can be judged again later by the rule that put it there and
        // not by whatever the server has tuned the rule to since.
        ChargeJudgement judgedBy = judgement();

        for (Perpetrator perpetrator : investigation.perpetrators()) {
            if (wasDefending(investigation, perpetrator.uniqueIdentifier())) {
                continue;
            }
            awardWantedLevel(perpetrator.uniqueIdentifier(), investigationId, award, sentenceMinutes, fineCents,
                    reason, judgedBy);
        }
    }

    /**
     * Whether this perpetrator's part in the death was defence - the deceased struck them first, or
     * they stepped in while the deceased was attacking somebody else. Players near an attack are
     * told they may step in without a wanted point; this is where that promise is kept.
     * <p>
     * Judged per perpetrator, never per case. The case-level self-defence flag answers for the
     * killer alone, and skipping the whole award on it - as this listener used to - let everyone
     * else's aggression ride out on the killer's verdict: A opens on B, B runs and opens on C, C
     * kills B, and A walked away unwanted because C had defended themselves. Now C's point is
     * waived and A's is not. The killer stays a perpetrator on the case either way - somebody died
     * and the case names who did it - the verdict only decides what it costs them.
     */
    private boolean wasDefending(@NotNull Investigation<?, ?> investigation, @NotNull UUID perpetratorId) {
        if (!(investigation instanceof MurderInvestigation murderInvestigation)) {
            return false;
        }
        try {
            return SelfDefenceResolver.wasDefending(
                    murderInvestigation.fight(),
                    murderInvestigation.victim().uniqueIdentifier(),
                    perpetratorId,
                    AttributionRules.from(investigationLifecycleConfig));
        } catch (IllegalStateException configNotLoaded) {
            // The rule cannot be read, so nobody is judged an aggressor on a guess: the stored
            // case-level verdict is the only answer left, and it covers at least the killer.
            return murderInvestigation.isSelfDefence();
        }
    }

    /** The rule in force now: the shipped defaults while the config cannot be read. */
    private @NotNull ChargeJudgement judgement() {
        return AttributionRules.from(investigationLifecycleConfig).judgement();
    }

    private void awardWantedLevel(
            @NotNull UUID perpetratorId, @NotNull UUID investigationId, int award, int sentenceMinutes,
            long fineCents, @NotNull String reason, @NotNull ChargeJudgement judgedBy) {
        PlayerRecordManager recordManager;
        try {
            recordManager = playerRecordManager.get();
        } catch (IllegalStateException notReady) {
            // Persistence disabled or not initialized yet; no criminal records exist to award onto.
            return;
        }

        recordManager
                .getOrCreateCriminalRecord(perpetratorId)
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    boolean alreadyAwarded = record.wantedLevelHistory().stream()
                            .anyMatch(entry -> entry.investigationUniqueIdentifier().filter(investigationId::equals).isPresent());
                    if (alreadyAwarded) {
                        return;
                    }

                    record.recordWantedLevelChange(WantedLevelChange.of(SOLVED_ACTOR, award)
                            .reason(reason).investigation(investigationId).sentenceMinutes(sentenceMinutes)
                            .fineCents(fineCents).judgedBy(judgedBy).build());

                    recordManager.saveCriminalRecord(record)
                            .exceptionally(ex -> {
                                StyledLog.error(logger, "Wanted", "Failed to persist wanted award for "
                                        + perpetratorId, ex);
                                return null;
                            });

                    StyledLog.info(logger, "Wanted",
                            "Awarded " + award + " wanted level(s) to perpetrator " + perpetratorId.toString() + " for solved investigation "
                                    + investigationId.toString());
                }))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Wanted", "Failed to load criminal record of perpetrator "
                            + perpetratorId, ex);
                    return null;
                });
    }

    private @NotNull String wantedAwardReason(@NotNull String caseName) {
        try {
            return investigationLifecycleConfig.get().getWantedAwardReason(caseName);
        } catch (IllegalStateException notLoaded) {
            return caseName;
        }
    }

    private int wantedAwardPerSolvedCase() {
        try {
            return investigationLifecycleConfig.get().wantedLevelPerSolvedCase();
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    /**
     * Whether the victim was somebody's pet. Read off the corpse, which is a {@link TameableCorpse}
     * for a pet whether the case was just opened or loaded back from the database.
     */
    private static boolean isPetCase(@NotNull Investigation<?, ?> investigation) {
        return investigation instanceof MurderInvestigation murderInvestigation
                && murderInvestigation.corpse() instanceof TameableCorpse;
    }

    private int sentenceMinutesForSolvedCase(boolean petVictim) {
        try {
            return investigationLifecycleConfig.get().sentenceMinutesForSolvedCase(petVictim);
        } catch (IllegalStateException notLoaded) {
            return 0;
        }
    }

    private double finePerSolvedCasePoint() {
        try {
            return investigationLifecycleConfig.get().finePerSolvedCasePoint();
        } catch (IllegalStateException notLoaded) {
            return 0.0D;
        }
    }
}
