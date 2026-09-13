package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provider for investigation menu configurations.
 * Holds all loaded investigation menu configs and provides access to them.
 */
public class InvestigationMenuConfigProvider {

    private @Nullable InvestigationDetailMenuSettings investigationDetailMenuConfig;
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

    public void setInvestigationDetailMenuConfig(@NotNull InvestigationDetailMenuSettings settings) {
        this.investigationDetailMenuConfig = settings;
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

    public @NotNull InvestigationDetailMenuSettings getInvestigationDetailMenuConfig() {
        if (investigationDetailMenuConfig == null) {
            throw new IllegalStateException("InvestigationDetailMenuConfig is not loaded yet.");
        }
        return investigationDetailMenuConfig;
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
        return investigationDetailMenuConfig != null
                && investigationClueListMenuConfig != null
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

