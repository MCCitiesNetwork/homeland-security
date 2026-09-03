package net.democracycraft.homelandSecurity.internal.data.config.game.tool.block;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;

/**
 * How a bench analysis runs: how long it takes, and what it sounds like while it does.
 * <p>
 * The duration scales with the size of the batch rather than being fixed, so a detective who
 * brings back an armful of evidence spends longer at the bench than one who brings a single item.
 */
@Configurable(name = "GeneratedScannerAnalysisConfig")
public class ScannerAnalysisConfig {

    @ConfigValue(fieldName = "ticks-per-clue", comment = "How long the analysis runs per item of evidence, in ticks (20 = 1 second). The total is this multiplied by the number of items in the batch.")
    private final int ticksPerClue;

    @ConfigValue(fieldName = "minimum-ticks", comment = "Shortest an analysis may run regardless of batch size, so a single item still reads as work rather than as an instant click.")
    private final int minimumTicks;

    @ConfigValue(fieldName = "working-sound", comment = "Sound repeated while the analysis runs. Leave empty to disable.")
    private final String workingSound;

    @ConfigValue(fieldName = "working-sound-interval-ticks", comment = "Ticks between repeats of the working sound.")
    private final int workingSoundIntervalTicks;

    @ConfigValue(fieldName = "working-sound-volume", comment = "Volume of the working sound. A value of 0 or less falls back to 1.0.")
    private final double workingSoundVolume;

    @ConfigValue(fieldName = "working-sound-pitch", comment = "Pitch of the working sound. Rises towards the finish as the batch completes.")
    private final double workingSoundPitch;

    @ConfigValue(fieldName = "complete-sound", comment = "Sound played when the analysis finishes. Leave empty to disable.")
    private final String completeSound;

    @ConfigValue(fieldName = "complete-sound-volume", comment = "Volume of the completion sound. A value of 0 or less falls back to 1.0.")
    private final double completeSoundVolume;

    @ConfigValue(fieldName = "complete-sound-pitch", comment = "Pitch of the completion sound. A value of 0 or less falls back to 1.0.")
    private final double completeSoundPitch;

    @ConfigValue(fieldName = "actionbar-minimessage", comment = "Action bar shown while the analysis runs. Placeholders: %progress% (percent), %total% (items in the batch), %bar%.")
    private final String actionBarMiniMessage;

    @ConfigValue(fieldName = "actionbar-bar-length", comment = "How many characters wide the %bar% placeholder renders.")
    private final int actionBarLength;

    public ScannerAnalysisConfig(
            int ticksPerClue,
            int minimumTicks,
            @NotNull String workingSound,
            int workingSoundIntervalTicks,
            double workingSoundVolume,
            double workingSoundPitch,
            @NotNull String completeSound,
            double completeSoundVolume,
            double completeSoundPitch,
            @NotNull String actionBarMiniMessage,
            int actionBarLength
    ) {
        this.ticksPerClue = ticksPerClue;
        this.minimumTicks = minimumTicks;
        this.workingSound = workingSound;
        this.workingSoundIntervalTicks = workingSoundIntervalTicks;
        this.workingSoundVolume = workingSoundVolume;
        this.workingSoundPitch = workingSoundPitch;
        this.completeSound = completeSound;
        this.completeSoundVolume = completeSoundVolume;
        this.completeSoundPitch = completeSoundPitch;
        this.actionBarMiniMessage = actionBarMiniMessage;
        this.actionBarLength = actionBarLength;
    }

    public ScannerAnalysisConfig(@NotNull GeneratedScannerAnalysisConfig generated) {
        this(
                generated.getTicksPerClue(),
                generated.getMinimumTicks(),
                generated.getWorkingSound(),
                generated.getWorkingSoundIntervalTicks(),
                generated.getWorkingSoundVolume(),
                generated.getWorkingSoundPitch(),
                generated.getCompleteSound(),
                generated.getCompleteSoundVolume(),
                generated.getCompleteSoundPitch(),
                generated.getActionBarMiniMessage(),
                generated.getActionBarLength()
        );
    }

    /**
     * How long a batch of the given size should take, never shorter than the configured floor.
     */
    public long durationTicks(int clueCount) {
        long perClue = (long) Math.max(1, ticksPerClue) * Math.max(1, clueCount);
        return Math.max(Math.max(1, minimumTicks), perClue);
    }

    public @NotNull String getWorkingSound() {
        return workingSound == null ? "" : workingSound;
    }

    public int getWorkingSoundIntervalTicks() {
        return workingSoundIntervalTicks > 0 ? workingSoundIntervalTicks : 10;
    }

    public float getWorkingSoundVolume() {
        return workingSoundVolume > 0.0d ? (float) workingSoundVolume : 1.0f;
    }

    public float getWorkingSoundPitch() {
        return workingSoundPitch > 0.0d ? (float) workingSoundPitch : 1.0f;
    }

    public @NotNull String getCompleteSound() {
        return completeSound == null ? "" : completeSound;
    }

    public float getCompleteSoundVolume() {
        return completeSoundVolume > 0.0d ? (float) completeSoundVolume : 1.0f;
    }

    public float getCompleteSoundPitch() {
        return completeSoundPitch > 0.0d ? (float) completeSoundPitch : 1.0f;
    }

    public @NotNull String getActionBarMiniMessage() {
        return actionBarMiniMessage == null ? "" : actionBarMiniMessage;
    }

    public int getActionBarLength() {
        return actionBarLength > 0 ? Math.min(actionBarLength, 64) : 20;
    }
}
