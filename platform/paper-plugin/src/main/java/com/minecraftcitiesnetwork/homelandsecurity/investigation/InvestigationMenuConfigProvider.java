package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.CaseAdminCluesMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.CaseAdminMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.DeleteCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.RemoveDetectiveConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.admin.SetProgressMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.AttackListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.DropCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationClueListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationCorpseClueMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationItemClueMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.InvestigationSuspectListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.MurderInvestigationMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.SuspectDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.WeaponAttackMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.StepDetailMenuSettings;

/**
 * Provider for investigation menu configurations.
 * Holds all loaded investigation menu configs and provides access to them.
 */
public class InvestigationMenuConfigProvider {

    private final @NotNull AtomicReference<InvestigationClueListMenuSettings> investigationClueListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<InvestigationItemClueMenuSettings> investigationItemClueMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<InvestigationCorpseClueMenuSettings> investigationCorpseClueMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<InvestigationSuspectListMenuSettings> investigationSuspectListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<SuspectDetailMenuSettings> suspectDetailMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<InvestigationStepsMenuSettings> investigationStepsMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<StepDetailMenuSettings> stepDetailMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<MurderInvestigationMenuSettings> murderInvestigationDetailMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<AttackListMenuSettings> attackListMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<WeaponAttackMenuSettings> weaponAttackMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<CaseAdminMenuSettings> caseAdminMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<RemoveDetectiveConfirmMenuSettings> removeDetectiveConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<DropCaseConfirmMenuSettings> dropCaseConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<DeleteCaseConfirmMenuSettings> deleteCaseConfirmMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<CaseAdminCluesMenuSettings> caseAdminCluesMenuConfig = new AtomicReference<>();
    private final @NotNull AtomicReference<SetProgressMenuSettings> setProgressMenuConfig = new AtomicReference<>();

    public void setCaseAdminCluesMenuConfig(@NotNull CaseAdminCluesMenuSettings settings) {
        this.caseAdminCluesMenuConfig.set(settings);
    }

    public void setSetProgressMenuConfig(@NotNull SetProgressMenuSettings settings) {
        this.setProgressMenuConfig.set(settings);
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull CaseAdminCluesMenuSettings caseAdminCluesMenuConfig() {
        return Optional.ofNullable(caseAdminCluesMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("CaseAdminCluesMenuConfig is not loaded yet."));
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull SetProgressMenuSettings setProgressMenuConfig() {
        return Optional.ofNullable(setProgressMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("SetProgressMenuConfig is not loaded yet."));
    }

    public void setCaseAdminMenuConfig(@NotNull CaseAdminMenuSettings settings) {
        this.caseAdminMenuConfig.set(settings);
    }

    public void setRemoveDetectiveConfirmMenuConfig(@NotNull RemoveDetectiveConfirmMenuSettings settings) {
        this.removeDetectiveConfirmMenuConfig.set(settings);
    }

    public void setDropCaseConfirmMenuConfig(@NotNull DropCaseConfirmMenuSettings settings) {
        this.dropCaseConfirmMenuConfig.set(settings);
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull DropCaseConfirmMenuSettings dropCaseConfirmMenuConfig() {
        return Optional.ofNullable(dropCaseConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("DropCaseConfirmMenuConfig is not loaded yet."));
    }

    public void setDeleteCaseConfirmMenuConfig(@NotNull DeleteCaseConfirmMenuSettings settings) {
        this.deleteCaseConfirmMenuConfig.set(settings);
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull CaseAdminMenuSettings caseAdminMenuConfig() {
        return Optional.ofNullable(caseAdminMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("CaseAdminMenuConfig is not loaded yet."));
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull RemoveDetectiveConfirmMenuSettings removeDetectiveConfirmMenuConfig() {
        return Optional.ofNullable(removeDetectiveConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("RemoveDetectiveConfirmMenuConfig is not loaded yet."));
    }

    /** Read at dialog build time, never held: {@code /hs reload} swaps the instance. */
    public @NotNull DeleteCaseConfirmMenuSettings deleteCaseConfirmMenuConfig() {
        return Optional.ofNullable(deleteCaseConfirmMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("DeleteCaseConfirmMenuConfig is not loaded yet."));
    }

    public void setWeaponAttackMenuConfig(@NotNull WeaponAttackMenuSettings settings) {
        this.weaponAttackMenuConfig.set(settings);
    }

    public void setInvestigationClueListMenuConfig(@NotNull InvestigationClueListMenuSettings settings) {
        this.investigationClueListMenuConfig.set(settings);
    }

    public void setInvestigationItemClueMenuConfig(@NotNull InvestigationItemClueMenuSettings settings) {
        this.investigationItemClueMenuConfig.set(settings);
    }

    public void setInvestigationCorpseClueMenuConfig(@NotNull InvestigationCorpseClueMenuSettings settings) {
        this.investigationCorpseClueMenuConfig.set(settings);
    }

    public void setInvestigationSuspectListMenuConfig(@NotNull InvestigationSuspectListMenuSettings settings) {
        this.investigationSuspectListMenuConfig.set(settings);
    }

    public void setMurderInvestigationDetailMenuConfig(@NotNull MurderInvestigationMenuSettings settings) {
        this.murderInvestigationDetailMenuConfig.set(settings);
    }

    public void setAttackListMenuConfig(@NotNull AttackListMenuSettings settings) {
        this.attackListMenuConfig.set(settings);
    }

    public @NotNull InvestigationClueListMenuSettings investigationClueListMenuConfig() {
        return Optional.ofNullable(investigationClueListMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("InvestigationClueListMenuConfig is not loaded yet."));
    }

    public @NotNull InvestigationItemClueMenuSettings investigationItemClueMenuConfig() {
        return Optional.ofNullable(investigationItemClueMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("InvestigationItemClueMenuConfig is not loaded yet."));
    }

    public @NotNull InvestigationCorpseClueMenuSettings investigationCorpseClueMenuConfig() {
        return Optional.ofNullable(investigationCorpseClueMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("InvestigationCorpseClueMenuConfig is not loaded yet."));
    }

    public @NotNull InvestigationSuspectListMenuSettings investigationSuspectListMenuConfig() {
        return Optional.ofNullable(investigationSuspectListMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("InvestigationSuspectListMenuConfig is not loaded yet."));
    }

    public void setSuspectDetailMenuConfig(@NotNull SuspectDetailMenuSettings settings) {
        this.suspectDetailMenuConfig.set(settings);
    }

    public void setInvestigationStepsMenuConfig(@NotNull InvestigationStepsMenuSettings settings) {
        this.investigationStepsMenuConfig.set(settings);
    }

    public @NotNull InvestigationStepsMenuSettings investigationStepsMenuConfig() {
        return Optional.ofNullable(investigationStepsMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("InvestigationStepsMenuConfig is not loaded yet."));
    }

    public void setStepDetailMenuConfig(@NotNull StepDetailMenuSettings settings) {
        this.stepDetailMenuConfig.set(settings);
    }

    public @NotNull StepDetailMenuSettings stepDetailMenuConfig() {
        return Optional.ofNullable(stepDetailMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("StepDetailMenuConfig is not loaded yet."));
    }

    public @NotNull SuspectDetailMenuSettings suspectDetailMenuConfig() {
        return Optional.ofNullable(suspectDetailMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("SuspectDetailMenuConfig is not loaded yet."));
    }

    public @NotNull MurderInvestigationMenuSettings murderInvestigationDetailMenuConfig() {
        return Optional.ofNullable(murderInvestigationDetailMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("MurderInvestigationDetailMenuConfig is not loaded yet."));
    }

    public @NotNull AttackListMenuSettings attackListMenuConfig() {
        return Optional.ofNullable(attackListMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("AttackListMenuConfig is not loaded yet."));
    }

    public @NotNull WeaponAttackMenuSettings weaponAttackMenuConfig() {
        return Optional.ofNullable(weaponAttackMenuConfig.get())
                .orElseThrow(() -> new IllegalStateException("AttackListMenuConfig is not loaded yet."));
    }

    public boolean isFullyLoaded() {
        return investigationClueListMenuConfig.get() != null
                && investigationItemClueMenuConfig.get() != null
                && investigationCorpseClueMenuConfig.get() != null
                && investigationSuspectListMenuConfig.get() != null
                && suspectDetailMenuConfig.get() != null
                && investigationStepsMenuConfig.get() != null
                && stepDetailMenuConfig.get() != null
                && murderInvestigationDetailMenuConfig.get() != null
                && attackListMenuConfig.get() != null
                && weaponAttackMenuConfig.get() != null;
    }
}

