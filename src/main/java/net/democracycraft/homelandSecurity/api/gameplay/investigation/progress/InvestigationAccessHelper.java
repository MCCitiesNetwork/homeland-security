package net.democracycraft.homelandSecurity.api.gameplay.investigation.progress;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.permission.PermissionHelper;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Helper class for managing investigation access and progress.
 * <p>
 * Provides methods to check if a player can access specific sections of an investigation
 * based on their assignment status and accumulated progress.
 */
public final class InvestigationAccessHelper {

    private final InvestigationProgressConfig config;

    public InvestigationAccessHelper(@NotNull InvestigationProgressConfig config) {
        this.config = config;
    }

    // ==================== Access Checks ====================

    /**
     * Checks if a player can access an investigation at all.
     * <p>
     * A player can access an investigation if:
     * <ul>
     *   <li>They have the override permission, OR</li>
     *   <li>They are assigned as a detective to the investigation</li>
     * </ul>
     *
     * @param player the player to check
     * @param investigation the investigation to access
     * @return true if the player can access the investigation
     */
    public boolean canAccess(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        if (PermissionHelper.canOverrideInvestigation(player)) {
            return true;
        }
        return investigation.isDetective(player.getUniqueId());
    }

    /**
     * Checks if a player can view a specific section of an investigation.
     * <p>
     * A player can view a section if:
     * <ul>
     *   <li>They have the override permission, OR</li>
     *   <li>They are assigned AND have sufficient progress</li>
     * </ul>
     *
     * @param player the player to check
     * @param investigation the investigation
     * @param section the section to view
     * @return true if the player can view the section
     */
    public boolean canViewSection(@NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull InvestigationSection section) {
        if (PermissionHelper.canOverrideInvestigation(player)) {
            return true;
        }
        if (!investigation.isDetective(player.getUniqueId())) {
            return false;
        }
        int playerProgress = investigation.getDetectiveProgress(player.getUniqueId());
        int requiredProgress = config.getRequiredProgress(section);
        return playerProgress >= requiredProgress;
    }

    /**
     * Checks if a player has the minimum progress required for a specific threshold.
     *
     * @param player the player to check
     * @param investigation the investigation
     * @param requiredProgress the minimum progress required
     * @return true if the player has sufficient progress or override permission
     */
    public boolean hasMinimumProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int requiredProgress) {
        if (PermissionHelper.canOverrideInvestigation(player)) {
            return true;
        }
        if (!investigation.isDetective(player.getUniqueId())) {
            return false;
        }
        return investigation.getDetectiveProgress(player.getUniqueId()) >= requiredProgress;
    }

    // ==================== Progress Management ====================

    /**
     * Gets the current progress of a player on an investigation.
     *
     * @param player the player
     * @param investigation the investigation
     * @return the player's progress, or 0 if not assigned
     */
    public int getProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return investigation.getDetectiveProgress(player.getUniqueId());
    }

    /**
     * Sets the progress of a player on an investigation.
     *
     * @param player the player
     * @param investigation the investigation
     * @param progress the new progress value
     */
    public void setProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int progress) {
        investigation.setDetectiveProgress(player.getUniqueId(), Math.max(0, progress));
    }

    /**
     * Increments the progress of a player on an investigation.
     *
     * @param player the player
     * @param investigation the investigation
     * @param amount the amount to add (can be negative)
     * @return the new progress value
     */
    public int incrementProgress(@NotNull Player player, @NotNull Investigation<?, ?> investigation, int amount) {
        int currentProgress = investigation.getDetectiveProgress(player.getUniqueId());
        int newProgress = Math.max(0, currentProgress + amount);
        investigation.setDetectiveProgress(player.getUniqueId(), newProgress);
        return newProgress;
    }

    // ==================== Progress Awards ====================

    /**
     * Awards progress for visiting the crime scene.
     *
     * @param player the player
     * @param investigation the investigation
     * @return the new progress value
     */
    public int awardVisitCrimeScene(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return incrementProgress(player, investigation, config.getAwardVisitCrimeScene());
    }

    /**
     * Awards progress for brushing a clue from the crime scene.
     * <p>
     * The points are calculated based on the total number of clues in the investigation,
     * so that brushing all clues always gives the same total points regardless of count.
     *
     * @param player the player
     * @param investigation the investigation
     * @return the new progress value
     */
    public int awardBrushClue(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        int totalClues = investigation.getClues().size();
        int award = config.calculateClueBrushAward(totalClues);
        return incrementProgress(player, investigation, award);
    }

    /**
     * Awards progress for analyzing evidence.
     *
     * @param player the player
     * @param investigation the investigation
     * @return the new progress value
     */
    public int awardAnalyzeEvidence(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return incrementProgress(player, investigation, config.getAwardAnalyzeEvidence());
    }


    // ==================== Section-specific Checks ====================

    /**
     * Checks if the player can view basic investigation info.
     */
    public boolean canViewBasicInfo(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.BASIC_INFO);
    }

    /**
     * Checks if the player can view investigation clues.
     */
    public boolean canViewClues(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.CLUES);
    }

    /**
     * Checks if the player can view suspects.
     */
    public boolean canViewSuspects(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.SUSPECTS);
    }

    /**
     * Checks if the player can view victim details.
     */
    public boolean canViewVictimDetails(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.VICTIM_DETAILS);
    }

    /**
     * Checks if the player can access crime scene teleport.
     */
    public boolean canAccessCrimeScene(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.CRIME_SCENE);
    }

    /**
     * Checks if the player can view fight details (murder investigations).
     */
    public boolean canViewFightDetails(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.FIGHT_DETAILS);
    }

    /**
     * Checks if the player can solve/close the case.
     */
    public boolean canSolveCase(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        return canViewSection(player, investigation, InvestigationSection.SOLVE_CASE);
    }

    // ==================== Utility ====================

    /**
     * Gets the progress configuration.
     *
     * @return the progress configuration
     */
    public @NotNull InvestigationProgressConfig getConfig() {
        return config;
    }

    /**
     * Gets the required progress for a section.
     *
     * @param section the section
     * @return the required progress points
     */
    public int getRequiredProgress(@NotNull InvestigationSection section) {
        return config.getRequiredProgress(section);
    }

    /**
     * Calculates the percentage of progress towards a section.
     *
     * @param player the player
     * @param investigation the investigation
     * @param section the target section
     * @return the percentage (0-100), capped at 100
     */
    public int getProgressPercentage(@NotNull Player player, @NotNull Investigation<?, ?> investigation, @NotNull InvestigationSection section) {
        int current = getProgress(player, investigation);
        int required = config.getRequiredProgress(section);
        if (required <= 0) {
            return 100;
        }
        return Math.min(100, (current * 100) / required);
    }
}
