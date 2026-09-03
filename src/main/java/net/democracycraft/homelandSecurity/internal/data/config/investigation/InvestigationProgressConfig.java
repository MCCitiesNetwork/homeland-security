package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

/**
 * Configuration for investigation progress thresholds and scaling.
 * <p>
 * Defines the progress points required to unlock each section of an investigation,
 * the points awarded for various detective actions, and how long a detective may hold
 * a case before it is taken away from them.
 */
@Configurable(name = "GeneratedInvestigationProgressConfig")
public class InvestigationProgressConfig {

    /**
     * Lower bound for the inactivity sweep interval. Guards against a missing config key, which the
     * generated config leaves at {@code 0}, causing every investigation lookup to trigger a sweep.
     */
    public static final int MINIMUM_INACTIVITY_CHECK_INTERVAL_SECONDS = 5;

    // Progress Thresholds

    @ConfigValue(fieldName = "progress-view-basic", comment = "Progress required to view basic investigation info (title, status)")
    private final int progressViewBasic;

    @ConfigValue(fieldName = "progress-view-clues", comment = "Progress required to view investigation clues")
    private final int progressViewClues;

    @ConfigValue(fieldName = "progress-view-suspects", comment = "Progress required to view suspects/perpetrators")
    private final int progressViewSuspects;

    @ConfigValue(fieldName = "progress-view-victim-details", comment = "Progress required to view detailed victim information")
    private final int progressViewVictimDetails;

    @ConfigValue(fieldName = "progress-view-crime-scene", comment = "Progress required to access crime scene teleport")
    private final int progressViewCrimeScene;

    @ConfigValue(fieldName = "progress-view-fight-details", comment = "Progress required to view fight/attack details (murder investigations)")
    private final int progressViewFightDetails;

    @ConfigValue(fieldName = "progress-solve-case", comment = "Progress required to solve/close the case")
    private final int progressSolveCase;

    // Progress Awards

    @ConfigValue(fieldName = "award-visit-crime-scene", comment = "Progress points awarded for visiting the crime scene")
    private final int awardVisitCrimeScene;

    @ConfigValue(fieldName = "award-all-clues-brushed", comment = "Total progress points for brushing ALL clues (divided by clue count)")
    private final int awardAllCluesBrushed;

    @ConfigValue(fieldName = "award-analyze-evidence", comment = "Total progress points for analyzing ALL evidence with the scanner, divided by the number of scannable clues - so a case with few clues is worth as much as a crowded one. A little higher than the brushing award because the corpse counts as a clue too.")
    private final int awardAnalyzeEvidence;

    // Detective Inactivity

    @ConfigValue(fieldName = "inactive-open-detective-time", comment = "Hours a detective may hold an OPEN investigation before the case is released back to REPORTED and the detective is dropped. Set to -1 to disable.")
    private final int inactiveOpenDetectiveTime;

    @ConfigValue(fieldName = "inactive-searched-detective-time", comment = "Hours after the detective started the case before a SEARCHED investigation goes COLD, assuming they never gathered enough points to close it. Must be greater than inactive-open-detective-time. Set to -1 to disable.")
    private final int inactiveSearchedDetectiveTime;

    @ConfigValue(fieldName = "inactivity-check-interval-seconds", comment = "Minimum seconds between detective inactivity sweeps. The sweep runs off InvestigationManager lookups instead of a scheduled task, so this only throttles how often it may do work.")
    private final int inactivityCheckIntervalSeconds;

    public InvestigationProgressConfig(
            int progressViewBasic,
            int progressViewClues,
            int progressViewSuspects,
            int progressViewVictimDetails,
            int progressViewCrimeScene,
            int progressViewFightDetails,
            int progressSolveCase,
            int awardVisitCrimeScene,
            int awardAllCluesBrushed,
            int awardAnalyzeEvidence,
            int inactiveOpenDetectiveTime,
            int inactiveSearchedDetectiveTime,
            int inactivityCheckIntervalSeconds
    ) {
        this.progressViewBasic = progressViewBasic;
        this.progressViewClues = progressViewClues;
        this.progressViewSuspects = progressViewSuspects;
        this.progressViewVictimDetails = progressViewVictimDetails;
        this.progressViewCrimeScene = progressViewCrimeScene;
        this.progressViewFightDetails = progressViewFightDetails;
        this.progressSolveCase = progressSolveCase;
        this.awardVisitCrimeScene = awardVisitCrimeScene;
        this.awardAllCluesBrushed = awardAllCluesBrushed;
        this.awardAnalyzeEvidence = awardAnalyzeEvidence;
        this.inactiveOpenDetectiveTime = inactiveOpenDetectiveTime;
        this.inactiveSearchedDetectiveTime = inactiveSearchedDetectiveTime;
        this.inactivityCheckIntervalSeconds = inactivityCheckIntervalSeconds;
    }

    public InvestigationProgressConfig(@NotNull GeneratedInvestigationProgressConfig generated) {
        this(
                generated.getProgressViewBasic(),
                generated.getProgressViewClues(),
                generated.getProgressViewSuspects(),
                generated.getProgressViewVictimDetails(),
                generated.getProgressViewCrimeScene(),
                generated.getProgressViewFightDetails(),
                generated.getProgressSolveCase(),
                generated.getAwardVisitCrimeScene(),
                generated.getAwardAllCluesBrushed(),
                generated.getAwardAnalyzeEvidence(),
                generated.getInactiveOpenDetectiveTime(),
                generated.getInactiveSearchedDetectiveTime(),
                generated.getInactivityCheckIntervalSeconds()
        );
    }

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

    public int getProgressViewBasic() {
        return progressViewBasic;
    }

    public int getProgressViewClues() {
        return progressViewClues;
    }

    public int getProgressViewSuspects() {
        return progressViewSuspects;
    }

    public int getProgressViewVictimDetails() {
        return progressViewVictimDetails;
    }

    public int getProgressViewCrimeScene() {
        return progressViewCrimeScene;
    }

    public int getProgressViewFightDetails() {
        return progressViewFightDetails;
    }

    public int getProgressSolveCase() {
        return progressSolveCase;
    }

    // Award Getters

    public int getAwardVisitCrimeScene() {
        return awardVisitCrimeScene;
    }

    public int getAwardAllCluesBrushed() {
        return awardAllCluesBrushed;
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

    public int getAwardAnalyzeEvidence() {
        return awardAnalyzeEvidence;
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

    // Detective Inactivity Getters

    /**
     * Gets the configured hours a detective may hold an OPEN investigation.
     *
     * @return the period in hours, or a value {@code <= 0} if disabled
     */
    public int getInactiveOpenDetectiveTime() {
        return inactiveOpenDetectiveTime;
    }

    /**
     * Gets the configured hours before a SEARCHED investigation goes cold.
     *
     * @return the period in hours, or a value {@code <= 0} if disabled
     */
    public int getInactiveSearchedDetectiveTime() {
        return inactiveSearchedDetectiveTime;
    }

    /**
     * Gets the configured minimum interval between inactivity sweeps.
     *
     * @return the interval in seconds
     */
    public int getInactivityCheckIntervalSeconds() {
        return inactivityCheckIntervalSeconds;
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
