package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedDisplayConfig")
public class DisplayConfig {

    @ConfigValue(fieldName = "status-open", comment = "Shown for an investigation a detective has claimed and is working")
    private final String statusOpen;

    @ConfigValue(fieldName = "status-solved", comment = "Shown for a closed, solved case")
    private final String statusSolved;

    @ConfigValue(fieldName = "status-reported", comment = "Shown for a reported case no detective has claimed yet")
    private final String statusReported;

    @ConfigValue(fieldName = "status-not-reported", comment = "Shown for a crime that happened but was never reported")
    private final String statusNotReported;

    @ConfigValue(fieldName = "status-cold", comment = "Shown for an archived, cold case")
    private final String statusCold;

    @ConfigValue(fieldName = "status-searched", comment = "Shown once the scene has been searched")
    private final String statusSearched;

    @ConfigValue(fieldName = "status-color-open", comment = "Colour tag lists tint a case name with instead of writing the status word, e.g. <green>")
    private final String statusColorOpen;

    @ConfigValue(fieldName = "status-color-solved", comment = "Colour tag for solved case names in lists")
    private final String statusColorSolved;

    @ConfigValue(fieldName = "status-color-reported", comment = "Colour tag for reported case names in lists")
    private final String statusColorReported;

    @ConfigValue(fieldName = "status-color-not-reported", comment = "Colour tag for unreported case names in lists")
    private final String statusColorNotReported;

    @ConfigValue(fieldName = "status-color-cold", comment = "Colour tag for cold case names in lists")
    private final String statusColorCold;

    @ConfigValue(fieldName = "status-color-searched", comment = "Colour tag for searched case names in lists")
    private final String statusColorSearched;

    @ConfigValue(fieldName = "death-cause-melee", comment = "Cause of death: killed with a held weapon")
    private final String deathCauseMelee;

    @ConfigValue(fieldName = "death-cause-shot", comment = "Cause of death: killed by a projectile")
    private final String deathCauseShot;

    @ConfigValue(fieldName = "death-cause-entity", comment = "Cause of death: killed by a creature")
    private final String deathCauseEntity;

    @ConfigValue(fieldName = "death-cause-unknown", comment = "Cause of death: could not be determined")
    private final String deathCauseUnknown;

    @ConfigValue(fieldName = "yes-text", comment = "Shown where a yes/no fact is true, e.g. self-defence confirmed")
    private final String yesText;

    @ConfigValue(fieldName = "no-text", comment = "Shown where a yes/no fact is false")
    private final String noText;

    @ConfigValue(fieldName = "date-format", comment = "Java date pattern for every timestamp shown to a player. An invalid pattern falls back to yyyy-MM-dd HH:mm")
    private final String dateFormat;

    public DisplayConfig(
            @NotNull String statusOpen,
            @NotNull String statusSolved,
            @NotNull String statusReported,
            @NotNull String statusNotReported,
            @NotNull String statusCold,
            @NotNull String statusSearched,
            @NotNull String statusColorOpen,
            @NotNull String statusColorSolved,
            @NotNull String statusColorReported,
            @NotNull String statusColorNotReported,
            @NotNull String statusColorCold,
            @NotNull String statusColorSearched,
            @NotNull String deathCauseMelee,
            @NotNull String deathCauseShot,
            @NotNull String deathCauseEntity,
            @NotNull String deathCauseUnknown,
            @NotNull String yesText,
            @NotNull String noText,
            @NotNull String dateFormat
    ) {
        this.statusOpen = statusOpen;
        this.statusSolved = statusSolved;
        this.statusReported = statusReported;
        this.statusNotReported = statusNotReported;
        this.statusCold = statusCold;
        this.statusSearched = statusSearched;
        this.statusColorOpen = statusColorOpen;
        this.statusColorSolved = statusColorSolved;
        this.statusColorReported = statusColorReported;
        this.statusColorNotReported = statusColorNotReported;
        this.statusColorCold = statusColorCold;
        this.statusColorSearched = statusColorSearched;
        this.deathCauseMelee = deathCauseMelee;
        this.deathCauseShot = deathCauseShot;
        this.deathCauseEntity = deathCauseEntity;
        this.deathCauseUnknown = deathCauseUnknown;
        this.yesText = yesText;
        this.noText = noText;
        this.dateFormat = dateFormat;
    }

    public DisplayConfig(@NotNull GeneratedDisplayConfig config) {
        this(
                config.getStatusOpen(),
                config.getStatusSolved(),
                config.getStatusReported(),
                config.getStatusNotReported(),
                config.getStatusCold(),
                config.getStatusSearched(),
                config.getStatusColorOpen(),
                config.getStatusColorSolved(),
                config.getStatusColorReported(),
                config.getStatusColorNotReported(),
                config.getStatusColorCold(),
                config.getStatusColorSearched(),
                config.getDeathCauseMelee(),
                config.getDeathCauseShot(),
                config.getDeathCauseEntity(),
                config.getDeathCauseUnknown(),
                config.getYesText(),
                config.getNoText(),
                config.getDateFormat()
        );
    }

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
        return labels;
    }

    public @NotNull String getYesText() {
        return yesText;
    }

    public @NotNull String getNoText() {
        return noText;
    }

    public @NotNull String getDateFormat() {
        return dateFormat;
    }
}
