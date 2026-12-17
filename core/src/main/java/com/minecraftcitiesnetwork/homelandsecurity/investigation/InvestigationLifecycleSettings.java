package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * How long investigations and fights last, who a death is charged to, when a hazard is somebody's
 * doing, and how a missed shot is judged. What each setting does is written above it in {@code investigation-lifecycle.yml}; the
 * near-miss settings become a rule, and are floored, in {@code ShotIntentRules}.
 *
 * @param investigationExpirationMinutes      minutes after which an investigation expires, or -1 if
 *                                            disabled
 * @param maxActiveInvestigationsPerDetective active investigations one detective may hold, or -1 for
 *                                            unlimited
 * @param investigationIdleTimeoutHours       hours without activity before an investigation is stale,
 *                                            or -1 if disabled
 * @param wantedLevelPerSolvedCase            wanted levels awarded to each perpetrator of a solved
 *                                            case; 0 or less disables the award
 * @param sentenceMinutesPerSolvedCase        minutes of jail time the solved-case charge adds to the
 *                                            perpetrator's next sentence; negative reads as 0
 * @param sentenceMinutesPerSolvedPetCase     the same, for a case whose victim was somebody's pet;
 *                                            negative reads as 0
 * @param finePerSolvedCasePoint              money the solved-case charge is fined per wanted point
 *                                            it carries, levied when the perpetrator is jailed for
 *                                            it; negative reads as 0
 * @param fightInactivityTimeoutSeconds       seconds without a hit before a later attack starts a new
 *                                            fight. Zero or less reads as the built-in 120: a zero
 *                                            window would put every hit of one brawl in its own fight,
 *                                            and a murder would be investigated with a single attack
 * @param fightMaxDistanceBlocks              how far from its last hit a fight may reach to claim the
 *                                            next one. Zero reads as the built-in 100, for the same
 *                                            reason; a negative value turns the limit off
 * @param deathAttributionWindowSeconds       seconds before a death within which a hit still counts as
 *                                            part of it, and the longest lull that still leaves two
 *                                            players in one exchange when self-defence is judged;
 *                                            zero or less reads as the built-in 30
 * @param blameFairShareFraction              the fraction of a fair share of the damage that makes
 *                                            somebody a party to a killing they did not land the final
 *                                            blow of. Only a negative value reads as the built-in 0.8:
 *                                            zero is a real setting, which charges everyone who landed
 *                                            a hit
 * @param defendOthersNoticeRadiusBlocks      how far from an attack other players are told they may
 *                                            defend the player attacked; zero or less tells nobody
 * @param allowDefendingOthers                whether stepping in against an attacker to save the
 *                                            player they are attacking counts as defence; off, only
 *                                            defending yourself does, and nobody is told they may
 * @param stepInGraceSeconds                  seconds after the attacker killed the person being
 *                                            defended that a told bystander's first blow on the
 *                                            attacker still counts as stepping in. Negative reads as
 *                                            zero, and it is never longer than the attribution window
 * @param hazardKillWindowSeconds             seconds a hazard goes on counting as the hit of whoever
 *                                            put somebody in it. Zero is a real setting, which
 *                                            switches the rule off; negative reads as zero
 * @param hazardKillStartSeconds              seconds within which the fall or the hazard has to
 *                                            begin; zero or less reads as the built-in 1
 * @param hazardKillMaxFlightSeconds          the longest a fall may last and still be charged; zero
 *                                            or less reads as the built-in 10
 */
@ConfigSerializable
public record InvestigationLifecycleSettings(
        @Setting("investigation-expiration-minutes") int investigationExpirationMinutes,
        @Setting("max-active-investigations-per-detective") int maxActiveInvestigationsPerDetective,
        @Setting("investigation-idle-timeout-hours") int investigationIdleTimeoutHours,
        @Setting("wanted-level-per-solved-case") int wantedLevelPerSolvedCase,
        @Setting("wanted-award-reason") @Required @NotNull String wantedAwardReason,
        @Setting("sentence-minutes-per-solved-case") int sentenceMinutesPerSolvedCase,
        @Setting("sentence-minutes-per-solved-pet-case") int sentenceMinutesPerSolvedPetCase,
        @Setting("fine-per-solved-case-point") double finePerSolvedCasePoint,
        @Setting("fight-inactivity-timeout-seconds") int fightInactivityTimeoutSeconds,
        @Setting("death-attribution-window-seconds") int deathAttributionWindowSeconds,
        @Setting("blame-fair-share-fraction") double blameFairShareFraction,
        @Setting("disable-projectile-misses") boolean disableProjectileMisses,
        @Setting("fight-max-distance-blocks") int fightMaxDistanceBlocks,
        @Setting("near-miss-radius-blocks") double nearMissRadiusBlocks,
        @Setting("near-miss-muzzle-exclusion-blocks") double nearMissMuzzleExclusionBlocks,
        @Setting("near-miss-shooter-cooldown-ticks") int nearMissShooterCooldownTicks,
        @Setting("near-miss-max-evaluations-per-tick") int nearMissMaxEvaluationsPerTick,
        @Setting("near-miss-queue-size") int nearMissQueueSize,
        @Setting("defend-others-notice-radius-blocks") double defendOthersNoticeRadiusBlocks,
        @Setting("allow-defending-others") boolean allowDefendingOthers,
        @Setting("step-in-grace-seconds") int stepInGraceSeconds,
        @Setting("hazard-kill-window-seconds") int hazardKillWindowSeconds,
        @Setting("hazard-kill-start-seconds") double hazardKillStartSeconds,
        @Setting("hazard-kill-max-flight-seconds") int hazardKillMaxFlightSeconds,
        @Setting("fight-bar") boolean fightBar
) {

    /** Used when {@code fight-inactivity-timeout-seconds} is not positive, and by {@code FightLimits.DEFAULT}, so the number is written once. */
    public static final int DEFAULT_FIGHT_INACTIVITY_SECONDS = 120;
    private static final int DEFAULT_DEATH_ATTRIBUTION_WINDOW_SECONDS = 30;
    private static final double DEFAULT_BLAME_FAIR_SHARE_FRACTION = 0.8D;
    private static final double DEFAULT_HAZARD_KILL_START_SECONDS = 1.0D;
    private static final int DEFAULT_HAZARD_KILL_MAX_FLIGHT_SECONDS = 10;

    /** Used when {@code fight-max-distance-blocks} is zero, and by {@code FightLimits.DEFAULT}, so the number is written once. */
    public static final int DEFAULT_FIGHT_MAX_DISTANCE_BLOCKS = 100;

    public InvestigationLifecycleSettings {
        // A blank reason reads as the bare case reference.
        wantedAwardReason = wantedAwardReason.isBlank() ? "%case%" : wantedAwardReason;
        sentenceMinutesPerSolvedCase = Math.max(0, sentenceMinutesPerSolvedCase);
        sentenceMinutesPerSolvedPetCase = Math.max(0, sentenceMinutesPerSolvedPetCase);
        finePerSolvedCasePoint = Double.isFinite(finePerSolvedCasePoint) ? Math.max(0.0D, finePerSolvedCasePoint) : 0.0D;
        fightInactivityTimeoutSeconds = fightInactivityTimeoutSeconds > 0 ? fightInactivityTimeoutSeconds : DEFAULT_FIGHT_INACTIVITY_SECONDS;
        fightMaxDistanceBlocks = fightMaxDistanceBlocks == 0 ? DEFAULT_FIGHT_MAX_DISTANCE_BLOCKS : fightMaxDistanceBlocks;
        deathAttributionWindowSeconds = deathAttributionWindowSeconds > 0 ? deathAttributionWindowSeconds : DEFAULT_DEATH_ATTRIBUTION_WINDOW_SECONDS;
        // The grace extends an exchange, and an exchange ends at the window.
        stepInGraceSeconds = Math.clamp(stepInGraceSeconds, 0, deathAttributionWindowSeconds);
        blameFairShareFraction = blameFairShareFraction < 0.0D ? DEFAULT_BLAME_FAIR_SHARE_FRACTION : blameFairShareFraction;
        hazardKillWindowSeconds = Math.max(0, hazardKillWindowSeconds);
        hazardKillStartSeconds = Double.isFinite(hazardKillStartSeconds) && hazardKillStartSeconds > 0.0D
                ? hazardKillStartSeconds : DEFAULT_HAZARD_KILL_START_SECONDS;
        hazardKillMaxFlightSeconds = hazardKillMaxFlightSeconds > 0 ? hazardKillMaxFlightSeconds : DEFAULT_HAZARD_KILL_MAX_FLIGHT_SECONDS;
    }

    /**
     * The reason a solved-case wanted point is filed under, with the case named.
     */
    public @NotNull String getWantedAwardReason(@NotNull String caseName) {
        return wantedAwardReason.replace("%case%", caseName);
    }

    /**
     * Minutes of jail time a solved case's charge carries: a pet's death is its own crime, with its
     * own sentence, and a player's is the other.
     */
    public int sentenceMinutesForSolvedCase(boolean petVictim) {
        return petVictim ? sentenceMinutesPerSolvedPetCase : sentenceMinutesPerSolvedCase;
    }

    /**
     * Whether a projectile that hit nobody is recorded as an attack against whoever its path was
     * aimed at.
     * <p>
     * Gates the recording only. A projectile that actually hits somebody is recorded in full either
     * way, weapon and flight distance included.
     *
     * @return true while misses are recorded, which is the default
     */
    public boolean areProjectileMissesEnabled() {
        return !disableProjectileMisses;
    }

    /**
     * Checks if investigation expiration is enabled.
     *
     * @return true if expiration is enabled (days >= 0)
     */
    public boolean isExpirationEnabled() {
        return investigationExpirationMinutes >= 0;
    }

    /**
     * Checks if detective workload limit is enabled.
     *
     * @return true if limit is enabled (max > 0)
     */
    public boolean isWorkloadLimitEnabled() {
        return maxActiveInvestigationsPerDetective > 0;
    }

    /**
     * Checks if idle timeout is enabled.
     *
     * @return true if idle timeout is enabled (hours >= 0)
     */
    public boolean isIdleTimeoutEnabled() {
        return investigationIdleTimeoutHours >= 0;
    }
}
