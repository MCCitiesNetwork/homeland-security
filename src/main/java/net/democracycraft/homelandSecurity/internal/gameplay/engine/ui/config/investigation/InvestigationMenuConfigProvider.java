package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Provider for investigation menu configurations.
 * Holds all loaded investigation menu configs and provides access to them.
 */
public class InvestigationMenuConfigProvider {

    private final HomelandSecurity plugin;

    private @Nullable GeneratedInvestigationListMenuConfig investigationListMenuConfig;
    private @Nullable GeneratedInvestigationDetailMenuConfig investigationDetailMenuConfig;
    private @Nullable GeneratedInvestigationClueListMenuConfig investigationClueListMenuConfig;
    private @Nullable GeneratedInvestigationItemClueMenuConfig investigationItemClueMenuConfig;
    private @Nullable GeneratedInvestigationCorpseClueMenuConfig investigationCorpseClueMenuConfig;
    private @Nullable GeneratedInvestigationSuspectListMenuConfig investigationSuspectListMenuConfig;
    private @Nullable GeneratedSuspectDetailMenuConfig suspectDetailMenuConfig;
    private @Nullable GeneratedInvestigationStepsMenuConfig investigationStepsMenuConfig;
    private @Nullable GeneratedStepDetailMenuConfig stepDetailMenuConfig;
    private @Nullable GeneratedVictimDetailMenuConfig victimDetailMenuConfig;
    private @Nullable GeneratedMurderInvestigationMenuConfig murderInvestigationDetailMenuConfig;
    private @Nullable GeneratedFightMenuConfig fightDetailMenuConfig;
    private @Nullable GeneratedAttackListMenuConfig attackListMenuConfig;
    private @Nullable GeneratedWeaponAttackMenuConfig weaponAttackMenuConfig;

    public InvestigationMenuConfigProvider(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    public void setInvestigationListMenuConfig(@NotNull GeneratedInvestigationListMenuConfig config) {
        this.investigationListMenuConfig = config;
    }

    public void setInvestigationDetailMenuConfig(@NotNull GeneratedInvestigationDetailMenuConfig config) {
        this.investigationDetailMenuConfig = config;
    }

    public void setWeaponAttackMenuConfig(@NotNull GeneratedWeaponAttackMenuConfig config) {
        this.weaponAttackMenuConfig = config;
    }

    public void setInvestigationClueListMenuConfig(@NotNull GeneratedInvestigationClueListMenuConfig config) {
        this.investigationClueListMenuConfig = config;
    }

    public void setInvestigationItemClueMenuConfig(@NotNull GeneratedInvestigationItemClueMenuConfig config) {
        this.investigationItemClueMenuConfig = config;
    }

    public void setInvestigationCorpseClueMenuConfig(@NotNull GeneratedInvestigationCorpseClueMenuConfig config) {
        this.investigationCorpseClueMenuConfig = config;
    }

    public void setInvestigationSuspectListMenuConfig(@NotNull GeneratedInvestigationSuspectListMenuConfig config) {
        this.investigationSuspectListMenuConfig = config;
    }

    public void setVictimDetailMenuConfig(@NotNull GeneratedVictimDetailMenuConfig config) {
        this.victimDetailMenuConfig = config;
    }

    public void setMurderInvestigationDetailMenuConfig(@NotNull GeneratedMurderInvestigationMenuConfig config) {
        this.murderInvestigationDetailMenuConfig = config;
    }

    public void setFightDetailMenuConfig(@NotNull GeneratedFightMenuConfig config) {
        this.fightDetailMenuConfig = config;
    }

    public void setAttackListMenuConfig(@NotNull GeneratedAttackListMenuConfig config) {
        this.attackListMenuConfig = config;
    }

    public @NotNull GeneratedInvestigationListMenuConfig getInvestigationListMenuConfig() {
        if (investigationListMenuConfig == null) {
            throw new IllegalStateException("InvestigationListMenuConfig is not loaded yet.");
        }
        return investigationListMenuConfig;
    }

    public @NotNull GeneratedInvestigationDetailMenuConfig getInvestigationDetailMenuConfig() {
        if (investigationDetailMenuConfig == null) {
            throw new IllegalStateException("InvestigationDetailMenuConfig is not loaded yet.");
        }
        return investigationDetailMenuConfig;
    }

    public @NotNull GeneratedInvestigationClueListMenuConfig getInvestigationClueListMenuConfig() {
        if (investigationClueListMenuConfig == null) {
            throw new IllegalStateException("InvestigationClueListMenuConfig is not loaded yet.");
        }
        return investigationClueListMenuConfig;
    }

    public @NotNull GeneratedInvestigationItemClueMenuConfig getInvestigationItemClueMenuConfig() {
        if (investigationItemClueMenuConfig == null) {
            throw new IllegalStateException("InvestigationItemClueMenuConfig is not loaded yet.");
        }
        return investigationItemClueMenuConfig;
    }

    public @NotNull GeneratedInvestigationCorpseClueMenuConfig getInvestigationCorpseClueMenuConfig() {
        if (investigationCorpseClueMenuConfig == null) {
            throw new IllegalStateException("InvestigationCorpseClueMenuConfig is not loaded yet.");
        }
        return investigationCorpseClueMenuConfig;
    }

    public @NotNull GeneratedInvestigationSuspectListMenuConfig getInvestigationSuspectListMenuConfig() {
        if (investigationSuspectListMenuConfig == null) {
            throw new IllegalStateException("InvestigationSuspectListMenuConfig is not loaded yet.");
        }
        return investigationSuspectListMenuConfig;
    }

    public void setSuspectDetailMenuConfig(@NotNull GeneratedSuspectDetailMenuConfig config) {
        this.suspectDetailMenuConfig = config;
    }

    public void setInvestigationStepsMenuConfig(@NotNull GeneratedInvestigationStepsMenuConfig config) {
        this.investigationStepsMenuConfig = config;
    }

    public @NotNull GeneratedInvestigationStepsMenuConfig getInvestigationStepsMenuConfig() {
        if (investigationStepsMenuConfig == null) {
            throw new IllegalStateException("InvestigationStepsMenuConfig is not loaded yet.");
        }
        return investigationStepsMenuConfig;
    }

    public void setStepDetailMenuConfig(@NotNull GeneratedStepDetailMenuConfig config) {
        this.stepDetailMenuConfig = config;
    }

    public @NotNull GeneratedStepDetailMenuConfig getStepDetailMenuConfig() {
        if (stepDetailMenuConfig == null) {
            throw new IllegalStateException("StepDetailMenuConfig is not loaded yet.");
        }
        return stepDetailMenuConfig;
    }

    public @NotNull GeneratedSuspectDetailMenuConfig getSuspectDetailMenuConfig() {
        if (suspectDetailMenuConfig == null) {
            throw new IllegalStateException("SuspectDetailMenuConfig is not loaded yet.");
        }
        return suspectDetailMenuConfig;
    }

    public @NotNull GeneratedVictimDetailMenuConfig getVictimDetailMenuConfig() {
        if (victimDetailMenuConfig == null) {
            throw new IllegalStateException("VictimDetailMenuConfig is not loaded yet.");
        }
        return victimDetailMenuConfig;
    }

    public @NotNull GeneratedMurderInvestigationMenuConfig getMurderInvestigationDetailMenuConfig() {
        if (murderInvestigationDetailMenuConfig == null) {
            throw new IllegalStateException("MurderInvestigationDetailMenuConfig is not loaded yet.");
        }
        return murderInvestigationDetailMenuConfig;
    }

    public @NotNull GeneratedFightMenuConfig getFightDetailMenuConfig() {
        if (fightDetailMenuConfig == null) {
            throw new IllegalStateException("FightDetailMenuConfig is not loaded yet.");
        }
        return fightDetailMenuConfig;
    }

    public @NotNull GeneratedAttackListMenuConfig getAttackListMenuConfig() {
        if (attackListMenuConfig == null) {
            throw new IllegalStateException("AttackListMenuConfig is not loaded yet.");
        }
        return attackListMenuConfig;
    }

    public @NotNull GeneratedWeaponAttackMenuConfig getWeaponAttackMenuConfig() {
        if (weaponAttackMenuConfig == null) {
            throw new IllegalStateException("AttackListMenuConfig is not loaded yet.");
        }
        return weaponAttackMenuConfig;
    }

    public boolean isFullyLoaded() {
        return investigationListMenuConfig != null
                && investigationDetailMenuConfig != null
                && investigationClueListMenuConfig != null
                && investigationItemClueMenuConfig != null
                && investigationCorpseClueMenuConfig != null
                && investigationSuspectListMenuConfig != null
                && suspectDetailMenuConfig != null
                && investigationStepsMenuConfig != null
                && stepDetailMenuConfig != null
                && victimDetailMenuConfig != null
                && murderInvestigationDetailMenuConfig != null
                && fightDetailMenuConfig != null
                && attackListMenuConfig != null
                && weaponAttackMenuConfig != null;
    }
}

