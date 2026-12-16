package com.minecraftcitiesnetwork.homelandsecurity.text;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.Map;

/**
 * Player-facing text for values the plugin otherwise renders straight from Java: enum constants,
 * booleans and timestamps.
 * <p>
 * The labels are read once into {@link com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues},
 * which every menu, command and message goes through, so a value reads the same everywhere it
 * appears.
 */
@ConfigSerializable
public record DisplaySettings(
        @Setting("status-open") @Required @NotNull String statusOpen,
        @Setting("status-solved") @Required @NotNull String statusSolved,
        @Setting("status-reported") @Required @NotNull String statusReported,
        @Setting("status-not-reported") @Required @NotNull String statusNotReported,
        @Setting("status-cold") @Required @NotNull String statusCold,
        @Setting("status-searched") @Required @NotNull String statusSearched,
        @Setting("status-color-open") @Required @NotNull String statusColorOpen,
        @Setting("status-color-solved") @Required @NotNull String statusColorSolved,
        @Setting("status-color-reported") @Required @NotNull String statusColorReported,
        @Setting("status-color-not-reported") @Required @NotNull String statusColorNotReported,
        @Setting("status-color-cold") @Required @NotNull String statusColorCold,
        @Setting("status-color-searched") @Required @NotNull String statusColorSearched,
        @Setting("death-cause-melee") @Required @NotNull String deathCauseMelee,
        @Setting("death-cause-shot") @Required @NotNull String deathCauseShot,
        @Setting("death-cause-entity") @Required @NotNull String deathCauseEntity,
        @Setting("death-cause-unknown") @Required @NotNull String deathCauseUnknown,
        @Setting("death-cause-hazard") @Required @NotNull String deathCauseHazard,
        @Setting("hazard-fall") @Required @NotNull String hazardFall,
        @Setting("hazard-void") @Required @NotNull String hazardVoid,
        @Setting("hazard-lava") @Required @NotNull String hazardLava,
        @Setting("hazard-fire") @Required @NotNull String hazardFire,
        @Setting("hazard-cactus") @Required @NotNull String hazardCactus,
        @Setting("hazard-berry-bush") @Required @NotNull String hazardBerryBush,
        @Setting("hazard-suffocation") @Required @NotNull String hazardSuffocation,
        @Setting("hazard-drowning") @Required @NotNull String hazardDrowning,
        @Setting("hazard-freezing") @Required @NotNull String hazardFreezing,
        @Setting("hazard-impact") @Required @NotNull String hazardImpact,
        @Setting("hazard-wither") @Required @NotNull String hazardWither,
        @Setting("hazard-poison") @Required @NotNull String hazardPoison,
        @Setting("hazard-unknown") @Required @NotNull String hazardUnknown,
        @Setting("attack-type-melee") @Required @NotNull String attackTypeMelee,
        @Setting("attack-type-projectile") @Required @NotNull String attackTypeProjectile,
        @Setting("attack-type-firearm") @Required @NotNull String attackTypeFirearm,
        @Setting("attack-type-unarmed") @Required @NotNull String attackTypeUnarmed,
        @Setting("attack-type-bite") @Required @NotNull String attackTypeBite,
        @Setting("attack-type-explosive") @Required @NotNull String attackTypeExplosive,
        @Setting("attack-type-creature") @Required @NotNull String attackTypeCreature,
        @Setting("attack-type-anonymous-melee") @Required @NotNull String attackTypeAnonymousMelee,
        @Setting("attack-type-anonymous-projectile") @Required @NotNull String attackTypeAnonymousProjectile,
        @Setting("yes-text") @Required @NotNull String yesText,
        @Setting("no-text") @Required @NotNull String noText,
        @Setting("date-format") @Required @NotNull String dateFormat
) {

    public @NotNull Map<InvestigationStatus, String> statusLabels() {
        Map<InvestigationStatus, String> labels = new EnumMap<>(InvestigationStatus.class);
        labels.put(InvestigationStatus.OPEN, statusOpen);
        labels.put(InvestigationStatus.SOLVED, statusSolved);
        labels.put(InvestigationStatus.REPORTED, statusReported);
        labels.put(InvestigationStatus.NOT_REPORTED, statusNotReported);
        labels.put(InvestigationStatus.COLD, statusCold);
        labels.put(InvestigationStatus.SEARCHED, statusSearched);
        return labels;
    }

    public @NotNull Map<InvestigationStatus, String> statusColors() {
        Map<InvestigationStatus, String> colors = new EnumMap<>(InvestigationStatus.class);
        colors.put(InvestigationStatus.OPEN, statusColorOpen);
        colors.put(InvestigationStatus.SOLVED, statusColorSolved);
        colors.put(InvestigationStatus.REPORTED, statusColorReported);
        colors.put(InvestigationStatus.NOT_REPORTED, statusColorNotReported);
        colors.put(InvestigationStatus.COLD, statusColorCold);
        colors.put(InvestigationStatus.SEARCHED, statusColorSearched);
        return colors;
    }

    public @NotNull Map<DeathCause, String> deathCauseLabels() {
        Map<DeathCause, String> labels = new EnumMap<>(DeathCause.class);
        labels.put(DeathCause.MELEE, deathCauseMelee);
        labels.put(DeathCause.SHOT, deathCauseShot);
        labels.put(DeathCause.ENTITY, deathCauseEntity);
        labels.put(DeathCause.UNKNOWN, deathCauseUnknown);
        labels.put(DeathCause.HAZARD, deathCauseHazard);
        return labels;
    }

    public @NotNull Map<Hazard, String> hazardLabels() {
        Map<Hazard, String> labels = new EnumMap<>(Hazard.class);
        labels.put(Hazard.FALL, hazardFall);
        labels.put(Hazard.VOID, hazardVoid);
        labels.put(Hazard.LAVA, hazardLava);
        labels.put(Hazard.FIRE, hazardFire);
        labels.put(Hazard.CACTUS, hazardCactus);
        labels.put(Hazard.BERRY_BUSH, hazardBerryBush);
        labels.put(Hazard.SUFFOCATION, hazardSuffocation);
        labels.put(Hazard.DROWNING, hazardDrowning);
        labels.put(Hazard.FREEZING, hazardFreezing);
        labels.put(Hazard.IMPACT, hazardImpact);
        labels.put(Hazard.WITHER, hazardWither);
        labels.put(Hazard.POISON, hazardPoison);
        labels.put(Hazard.UNKNOWN, hazardUnknown);
        return labels;
    }

    public @NotNull Map<AttackType, String> attackTypeLabels() {
        Map<AttackType, String> labels = new EnumMap<>(AttackType.class);
        labels.put(AttackType.MELEE, attackTypeMelee);
        labels.put(AttackType.PROJECTILE, attackTypeProjectile);
        labels.put(AttackType.FIREARM, attackTypeFirearm);
        labels.put(AttackType.UNARMED, attackTypeUnarmed);
        labels.put(AttackType.BITE, attackTypeBite);
        labels.put(AttackType.EXPLOSIVE, attackTypeExplosive);
        labels.put(AttackType.ANONYMOUS_MELEE, attackTypeAnonymousMelee);
        labels.put(AttackType.ANONYMOUS_PROJECTILE, attackTypeAnonymousProjectile);
        return labels;
    }
}
