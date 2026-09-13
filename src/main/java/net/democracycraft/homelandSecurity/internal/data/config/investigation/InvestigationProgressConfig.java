package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

/**
 * Configuration for investigation progress thresholds and scaling.
 * <p>
 * Defines the progress points required to unlock each section of an investigation,
 * the points awarded for various detective actions, and how long a detective may hold
 * a case before it is taken away from them.
 *
 * @param inactiveOpenDetectiveTime      hours a detective may hold an OPEN investigation, or 0 or
 *                                       less if disabled
 * @param inactiveSearchedDetectiveTime  hours before a SEARCHED investigation goes cold, or 0 or less
 *                                       if disabled
 * @param inactivityCheckIntervalSeconds the minimum interval between inactivity sweeps, in seconds
 */
@ConfigSerializable
public record InvestigationProgressConfig(
        // Progress Thresholds
        @Setting("progress-view-basic") int progressViewBasic,
        @Setting("progress-view-clues") int progressViewClues,
        @Setting("progress-view-suspects") int progressViewSuspects,
        @Setting("progress-view-victim-details") int progressViewVictimDetails,
        @Setting("progress-view-crime-scene") int progressViewCrimeScene,
        @Setting("progress-view-fight-details") int progressViewFightDetails,
        @Setting("progress-solve-case") int progressSolveCase,
        // Progress Awards
        @Setting("award-visit-crime-scene") int awardVisitCrimeScene,
        @Setting("award-all-clues-brushed") int awardAllCluesBrushed,
        @Setting("award-analyze-evidence") int awardAnalyzeEvidence,
        // Detective Inactivity
        @Setting("inactive-open-detective-time") int inactiveOpenDetectiveTime,
        @Setting("inactive-searched-detective-time") int inactiveSearchedDetectiveTime,
        @Setting("inactivity-check-interval-seconds") int inactivityCheckIntervalSeconds
) {

    /**
     * Lower bound for the inactivity sweep interval. Guards against a missing config key, which the
     * generated config leaves at {@code 0}, causing every investigation lookup to trigger a sweep.
     */
    public static final int MINIMUM_INACTIVITY_CHECK_INTERVAL_SECONDS = 5;

    // Threshold Getters

    /**
     * Gets the progress required for a specific investigation section.
     *
     * @param section the section to check
     * @return the required progress points
     */
    public int getRequiredProgress(@NotNull InvestigationSection section) {
        return switch (section) {
            case BASIC_INFO -> progressViewBasic;
            case CLUES -> progressViewClues;
            case SUSPECTS -> progressViewSuspects;
            case VICTIM_DETAILS -> progressViewVictimDetails;
            case CRIME_SCENE -> progressViewCrimeScene;
            case FIGHT_DETAILS -> progressViewFightDetails;
            case SOLVE_CASE -> progressSolveCase;
        };
    }

    /**
     * Calculates the progress points for brushing a single clue.
     * <p>
     * Rounded up, so brushing every clue is worth at least {@code award-all-clues-brushed}. Rounded
     * down it fell short of it: 100 points across 3 clues paid 33 each, so a detective who brushed
     * everything the case had sat on 99 and the section gated at 100 never opened. Nothing failed,
     * so nothing said so.
     * <p>
     * The cost of rounding up is that brushing everything can pay a few points over the configured
     * total - at most one per clue. Paying exactly the total would mean spreading the remainder
     * across specific clues, and neither award path knows which clue in the order it is holding.
     *
     * @param totalClueCount the total number of clues in the investigation
     * @return the progress points for brushing one clue
     */
    public int calculateClueBrushAward(int totalClueCount) {
        if (totalClueCount <= 0) {
            return 0;
        }
        return Math.ceilDiv(awardAllCluesBrushed, totalClueCount);
    }

    /**
     * Splits {@code award-analyze-evidence} across the clues that can be analyzed, mirroring
     * {@link #calculateClueBrushAward(int)}: analyzing every clue of an investigation is worth at
     * least the configured total no matter how many clues it has, so a case with few clues is not
     * worth less progress than a crowded one. Rounded up, for the reason given there.
     *
     * @param scannableClueCount how many clues of the investigation can be scanned
     * @return the progress points for analyzing one clue
     */
    public int calculateAnalyzeEvidenceAward(int scannableClueCount) {
        if (scannableClueCount <= 0) {
            return 0;
        }
        return Math.ceilDiv(awardAnalyzeEvidence, scannableClueCount);
    }

    /**
     * Gets the OPEN investigation hold period as milliseconds.
     *
     * @return the period in milliseconds
     */
    public long getInactiveOpenDetectiveTimeMillis() {
        return TimeUnit.HOURS.toMillis(inactiveOpenDetectiveTime);
    }

    /**
     * Gets the SEARCHED investigation cold period as milliseconds.
     *
     * @return the period in milliseconds
     */
    public long getInactiveSearchedDetectiveTimeMillis() {
        return TimeUnit.HOURS.toMillis(inactiveSearchedDetectiveTime);
    }

    /**
     * Gets the sweep interval as milliseconds, clamped to {@link #MINIMUM_INACTIVITY_CHECK_INTERVAL_SECONDS}
     * so that an unset or nonsensical config value cannot turn every investigation lookup into a sweep.
     *
     * @return the interval in milliseconds
     */
    public long getInactivityCheckIntervalMillis() {
        int seconds = Math.max(MINIMUM_INACTIVITY_CHECK_INTERVAL_SECONDS, inactivityCheckIntervalSeconds);
        return TimeUnit.SECONDS.toMillis(seconds);
    }

    /**
     * Checks if OPEN investigations should be released back to REPORTED after the configured period.
     *
     * @return true if the rule is enabled (hours > 0)
     */
    public boolean isOpenInactivityEnabled() {
        return inactiveOpenDetectiveTime > 0;
    }

    /**
     * Checks if SEARCHED investigations should go COLD after the configured period.
     *
     * @return true if the rule is enabled (hours > 0)
     */
    public boolean isSearchedInactivityEnabled() {
        return inactiveSearchedDetectiveTime > 0;
    }

    /**
     * Checks whether the two inactivity periods are consistent with each other.
     * <p>
     * Both periods are measured from the moment the detective started the case, so a SEARCHED period
     * that is not longer than the OPEN period leaves no time at all to work a searched case: it would
     * go cold on the first sweep after the crime scene is searched.
     *
     * @return true if both rules are enabled and the SEARCHED period is not longer than the OPEN period
     */
    public boolean hasConflictingInactivityPeriods() {
        return isOpenInactivityEnabled()
                && isSearchedInactivityEnabled()
                && inactiveSearchedDetectiveTime <= inactiveOpenDetectiveTime;
    }
}
