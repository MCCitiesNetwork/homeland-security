package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationSection;
import org.jetbrains.annotations.NotNull;

/**
 * Configuration for investigation progress thresholds and scaling.
 * <p>
 * Defines the progress points required to unlock each section of an investigation,
 * as well as the points awarded for various detective actions.
 */
@Configurable(name = "GeneratedInvestigationProgressConfig")
public class InvestigationProgressConfig {

    // ==================== Progress Thresholds ====================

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

    // ==================== Progress Awards ====================

    @ConfigValue(fieldName = "award-visit-crime-scene", comment = "Progress points awarded for visiting the crime scene")
    private final int awardVisitCrimeScene;

    @ConfigValue(fieldName = "award-all-clues-examined", comment = "Total progress points for examining ALL clues (divided by clue count)")
    private final int awardAllCluesExamined;

    @ConfigValue(fieldName = "award-analyze-evidence", comment = "Progress points awarded for analyzing evidence")
    private final int awardAnalyzeEvidence;

    public InvestigationProgressConfig(
            int progressViewBasic,
            int progressViewClues,
            int progressViewSuspects,
            int progressViewVictimDetails,
            int progressViewCrimeScene,
            int progressViewFightDetails,
            int progressSolveCase,
            int awardVisitCrimeScene,
            int awardAllCluesExamined,
            int awardAnalyzeEvidence
    ) {
        this.progressViewBasic = progressViewBasic;
        this.progressViewClues = progressViewClues;
        this.progressViewSuspects = progressViewSuspects;
        this.progressViewVictimDetails = progressViewVictimDetails;
        this.progressViewCrimeScene = progressViewCrimeScene;
        this.progressViewFightDetails = progressViewFightDetails;
        this.progressSolveCase = progressSolveCase;
        this.awardVisitCrimeScene = awardVisitCrimeScene;
        this.awardAllCluesExamined = awardAllCluesExamined;
        this.awardAnalyzeEvidence = awardAnalyzeEvidence;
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
                generated.getAwardAllCluesExamined(),
                generated.getAwardAnalyzeEvidence()
        );
    }

    // ==================== Threshold Getters ====================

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

    // ==================== Award Getters ====================

    public int getAwardVisitCrimeScene() {
        return awardVisitCrimeScene;
    }

    public int getAwardAllCluesExamined() {
        return awardAllCluesExamined;
    }

    /**
     * Calculates the progress points for examining a single clue.
     * The total points for all clues is divided by the clue count.
     *
     * @param totalClueCount the total number of clues in the investigation
     * @return the progress points for examining one clue
     */
    public int calculateClueExamineAward(int totalClueCount) {
        if (totalClueCount <= 0) {
            return 0;
        }
        return awardAllCluesExamined / totalClueCount;
    }

    public int getAwardAnalyzeEvidence() {
        return awardAnalyzeEvidence;
    }
}
