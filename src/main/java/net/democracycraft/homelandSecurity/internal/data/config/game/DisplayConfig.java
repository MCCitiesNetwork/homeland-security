package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.jetbrains.annotations.NotNull;

import java.util.EnumMap;
import java.util.Map;

/**
 * Player-facing text for values the plugin otherwise renders straight from Java: enum constants,
 * booleans and timestamps.
 * <p>
 * The labels are read once into {@link net.democracycraft.homelandSecurity.api.util.DisplayValues},
 * which every menu, command and message goes through, so a value reads the same everywhere it
 * appears.
 */
@ConfigSerializable
public record DisplayConfig(
        @Setting("status-open") String statusOpen,
        @Setting("status-solved") String statusSolved,
        @Setting("status-reported") String statusReported,
        @Setting("status-not-reported") String statusNotReported,
        @Setting("status-cold") String statusCold,
        @Setting("status-searched") String statusSearched,
        @Setting("status-color-open") String statusColorOpen,
        @Setting("status-color-solved") String statusColorSolved,
        @Setting("status-color-reported") String statusColorReported,
        @Setting("status-color-not-reported") String statusColorNotReported,
        @Setting("status-color-cold") String statusColorCold,
        @Setting("status-color-searched") String statusColorSearched,
        @Setting("death-cause-melee") String deathCauseMelee,
        @Setting("death-cause-shot") String deathCauseShot,
        @Setting("death-cause-entity") String deathCauseEntity,
        @Setting("death-cause-unknown") String deathCauseUnknown,
        @Setting("death-cause-hazard") String deathCauseHazard,
        @Setting("hazard-fall") String hazardFall,
        @Setting("hazard-void") String hazardVoid,
        @Setting("hazard-lava") String hazardLava,
        @Setting("hazard-fire") String hazardFire,
        @Setting("hazard-cactus") String hazardCactus,
        @Setting("hazard-berry-bush") String hazardBerryBush,
        @Setting("hazard-suffocation") String hazardSuffocation,
        @Setting("hazard-drowning") String hazardDrowning,
        @Setting("hazard-freezing") String hazardFreezing,
        @Setting("hazard-impact") String hazardImpact,
        @Setting("hazard-unknown") String hazardUnknown,
        @Setting("yes-text") String yesText,
        @Setting("no-text") String noText,
        @Setting("date-format") String dateFormat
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
        labels.put(Hazard.UNKNOWN, hazardUnknown);
        return labels;
    }
}
