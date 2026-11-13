package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provider for investigation menu configurations.
 * Holds all loaded investigation menu configs and provides access to them.
 */
public class InvestigationMenuConfigProvider {

    private @Nullable InvestigationClueListMenuSettings investigationClueListMenuConfig;
    private @Nullable InvestigationItemClueMenuSettings investigationItemClueMenuConfig;
    private @Nullable InvestigationCorpseClueMenuSettings investigationCorpseClueMenuConfig;
    private @Nullable InvestigationSuspectListMenuSettings investigationSuspectListMenuConfig;
    private @Nullable SuspectDetailMenuSettings suspectDetailMenuConfig;
    private @Nullable InvestigationStepsMenuSettings investigationStepsMenuConfig;
    private @Nullable StepDetailMenuSettings stepDetailMenuConfig;
    private @Nullable MurderInvestigationMenuSettings murderInvestigationDetailMenuConfig;
    private @Nullable AttackListMenuSettings attackListMenuConfig;
    private @Nullable WeaponAttackMenuSettings weaponAttackMenuConfig;
    private @Nullable CaseAdminMenuSettings caseAdminMenuConfig;
    private @Nullable RemoveDetectiveConfirmMenuSettings removeDetectiveConfirmMenuConfig;
    private @Nullable DeleteCaseConfirmMenuSettings deleteCaseConfirmMenuConfig;
    private @Nullable CaseAdminCluesMenuSettings caseAdminCluesMenuConfig;
    private @Nullable SetProgressMenuSettings setProgressMenuConfig;

    public void setCaseAdminCluesMenuConfig(@NotNull CaseAdminCluesMenuSettings settings) {
        this.caseAdminCluesMenuConfig = settings;
    }

    public void setSetProgressMenuConfig(@NotNull SetProgressMenuSettings settings) {
        this.setProgressMenuConfig = settings;
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull CaseAdminCluesMenuSettings getCaseAdminCluesMenuConfig() {
        if (caseAdminCluesMenuConfig == null) {
            throw new IllegalStateException("CaseAdminCluesMenuConfig is not loaded yet.");
        }
        return caseAdminCluesMenuConfig;
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull SetProgressMenuSettings getSetProgressMenuConfig() {
        if (setProgressMenuConfig == null) {
            throw new IllegalStateException("SetProgressMenuConfig is not loaded yet.");
        }
        return setProgressMenuConfig;
    }

    public void setCaseAdminMenuConfig(@NotNull CaseAdminMenuSettings settings) {
        this.caseAdminMenuConfig = settings;
    }

    public void setRemoveDetectiveConfirmMenuConfig(@NotNull RemoveDetectiveConfirmMenuSettings settings) {
        this.removeDetectiveConfirmMenuConfig = settings;
    }

    public void setDeleteCaseConfirmMenuConfig(@NotNull DeleteCaseConfirmMenuSettings settings) {
        this.deleteCaseConfirmMenuConfig = settings;
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull CaseAdminMenuSettings getCaseAdminMenuConfig() {
        if (caseAdminMenuConfig == null) {
            throw new IllegalStateException("CaseAdminMenuConfig is not loaded yet.");
        }
        return caseAdminMenuConfig;
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull RemoveDetectiveConfirmMenuSettings getRemoveDetectiveConfirmMenuConfig() {
        if (removeDetectiveConfirmMenuConfig == null) {
            throw new IllegalStateException("RemoveDetectiveConfirmMenuConfig is not loaded yet.");
        }
        return removeDetectiveConfirmMenuConfig;
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull DeleteCaseConfirmMenuSettings getDeleteCaseConfirmMenuConfig() {
        if (deleteCaseConfirmMenuConfig == null) {
            throw new IllegalStateException("DeleteCaseConfirmMenuConfig is not loaded yet.");
        }
        return deleteCaseConfirmMenuConfig;
    }

    public void setWeaponAttackMenuConfig(@NotNull WeaponAttackMenuSettings settings) {
        this.weaponAttackMenuConfig = settings;
    }

    public void setInvestigationClueListMenuConfig(@NotNull InvestigationClueListMenuSettings settings) {
        this.investigationClueListMenuConfig = settings;
    }

    public void setInvestigationItemClueMenuConfig(@NotNull InvestigationItemClueMenuSettings settings) {
        this.investigationItemClueMenuConfig = settings;
    }

    public void setInvestigationCorpseClueMenuConfig(@NotNull InvestigationCorpseClueMenuSettings settings) {
        this.investigationCorpseClueMenuConfig = settings;
    }

    public void setInvestigationSuspectListMenuConfig(@NotNull InvestigationSuspectListMenuSettings settings) {
        this.investigationSuspectListMenuConfig = settings;
    }

    public void setMurderInvestigationDetailMenuConfig(@NotNull MurderInvestigationMenuSettings settings) {
        this.murderInvestigationDetailMenuConfig = settings;
    }

    public void setAttackListMenuConfig(@NotNull AttackListMenuSettings settings) {
        this.attackListMenuConfig = settings;
    }

    public @NotNull InvestigationClueListMenuSettings getInvestigationClueListMenuConfig() {
        if (investigationClueListMenuConfig == null) {
            throw new IllegalStateException("InvestigationClueListMenuConfig is not loaded yet.");
        }
        return investigationClueListMenuConfig;
    }

    public @NotNull InvestigationItemClueMenuSettings getInvestigationItemClueMenuConfig() {
        if (investigationItemClueMenuConfig == null) {
            throw new IllegalStateException("InvestigationItemClueMenuConfig is not loaded yet.");
        }
        return investigationItemClueMenuConfig;
    }

    public @NotNull InvestigationCorpseClueMenuSettings getInvestigationCorpseClueMenuConfig() {
        if (investigationCorpseClueMenuConfig == null) {
            throw new IllegalStateException("InvestigationCorpseClueMenuConfig is not loaded yet.");
        }
        return investigationCorpseClueMenuConfig;
    }

    public @NotNull InvestigationSuspectListMenuSettings getInvestigationSuspectListMenuConfig() {
        if (investigationSuspectListMenuConfig == null) {
            throw new IllegalStateException("InvestigationSuspectListMenuConfig is not loaded yet.");
        }
        return investigationSuspectListMenuConfig;
    }

    public void setSuspectDetailMenuConfig(@NotNull SuspectDetailMenuSettings settings) {
        this.suspectDetailMenuConfig = settings;
    }

    public void setInvestigationStepsMenuConfig(@NotNull InvestigationStepsMenuSettings settings) {
        this.investigationStepsMenuConfig = settings;
    }

    public @NotNull InvestigationStepsMenuSettings getInvestigationStepsMenuConfig() {
        if (investigationStepsMenuConfig == null) {
            throw new IllegalStateException("InvestigationStepsMenuConfig is not loaded yet.");
        }
        return investigationStepsMenuConfig;
    }

    public void setStepDetailMenuConfig(@NotNull StepDetailMenuSettings settings) {
        this.stepDetailMenuConfig = settings;
    }

    public @NotNull StepDetailMenuSettings getStepDetailMenuConfig() {
        if (stepDetailMenuConfig == null) {
            throw new IllegalStateException("StepDetailMenuConfig is not loaded yet.");
        }
        return stepDetailMenuConfig;
    }

    public @NotNull SuspectDetailMenuSettings getSuspectDetailMenuConfig() {
        if (suspectDetailMenuConfig == null) {
            throw new IllegalStateException("SuspectDetailMenuConfig is not loaded yet.");
        }
        return suspectDetailMenuConfig;
    }

    public @NotNull MurderInvestigationMenuSettings getMurderInvestigationDetailMenuConfig() {
        if (murderInvestigationDetailMenuConfig == null) {
            throw new IllegalStateException("MurderInvestigationDetailMenuConfig is not loaded yet.");
        }
        return murderInvestigationDetailMenuConfig;
    }

    public @NotNull AttackListMenuSettings getAttackListMenuConfig() {
        if (attackListMenuConfig == null) {
            throw new IllegalStateException("AttackListMenuConfig is not loaded yet.");
        }
        return attackListMenuConfig;
    }

    public @NotNull WeaponAttackMenuSettings getWeaponAttackMenuConfig() {
        if (weaponAttackMenuConfig == null) {
            throw new IllegalStateException("AttackListMenuConfig is not loaded yet.");
        }
        return weaponAttackMenuConfig;
    }

    public boolean isFullyLoaded() {
        return investigationClueListMenuConfig != null
                && investigationItemClueMenuConfig != null
                && investigationCorpseClueMenuConfig != null
                && investigationSuspectListMenuConfig != null
                && suspectDetailMenuConfig != null
                && investigationStepsMenuConfig != null
                && stepDetailMenuConfig != null
                && murderInvestigationDetailMenuConfig != null
                && attackListMenuConfig != null
                && weaponAttackMenuConfig != null;
    }
}

