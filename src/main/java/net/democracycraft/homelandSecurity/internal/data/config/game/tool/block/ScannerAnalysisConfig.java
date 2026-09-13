package net.democracycraft.homelandSecurity.internal.data.config.game.tool.block;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * How a bench analysis runs: how long it takes, and what it sounds like while it does.
 * <p>
 * The duration scales with the size of the batch rather than being fixed, so a detective who
 * brings back an armful of evidence spends longer at the bench than one who brings a single item.
 */
@ConfigSerializable
public record ScannerAnalysisConfig(
        @Setting("ticks-per-clue") int ticksPerClue,
        @Setting("minimum-ticks") int minimumTicks,
        @Setting("working-sound") String workingSound,
        @Setting("working-sound-interval-ticks") int workingSoundIntervalTicks,
        @Setting("working-sound-volume") double workingSoundVolume,
        @Setting("working-sound-pitch") double workingSoundPitch,
        @Setting("complete-sound") String completeSound,
        @Setting("complete-sound-volume") double completeSoundVolume,
        @Setting("complete-sound-pitch") double completeSoundPitch,
        @Setting("actionbar-minimessage") String actionBarMiniMessage,
        @Setting("actionbar-bar-length") int actionBarLength
) {

    public ScannerAnalysisConfig {
        workingSound = workingSound == null ? "" : workingSound;
        workingSoundIntervalTicks = workingSoundIntervalTicks > 0 ? workingSoundIntervalTicks : 10;
        completeSound = completeSound == null ? "" : completeSound;
        actionBarMiniMessage = actionBarMiniMessage == null ? "" : actionBarMiniMessage;
    }

    /**
     * How long a batch of the given size should take, never shorter than the configured floor.
     */
    public long durationTicks(int clueCount) {
        long perClue = (long) Math.max(1, ticksPerClue) * Math.max(1, clueCount);
        return Math.max(Math.max(1, minimumTicks), perClue);
    }

    public float getWorkingSoundVolume() {
        return workingSoundVolume > 0.0d ? (float) workingSoundVolume : 1.0f;
    }

    public float getWorkingSoundPitch() {
        return workingSoundPitch > 0.0d ? (float) workingSoundPitch : 1.0f;
    }

    public float getCompleteSoundVolume() {
        return completeSoundVolume > 0.0d ? (float) completeSoundVolume : 1.0f;
    }

    public float getCompleteSoundPitch() {
        return completeSoundPitch > 0.0d ? (float) completeSoundPitch : 1.0f;
    }

    public int getActionBarLength() {
        return actionBarLength > 0 ? Math.min(actionBarLength, 64) : 20;
    }
}
