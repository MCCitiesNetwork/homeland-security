package com.minecraftcitiesnetwork.homelandsecurity.tool.block;

import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * How a bench analysis runs: how long it takes, and what it sounds like while it does.
 * <p>
 * The duration scales with the size of the batch rather than being fixed, so a detective who
 * brings back an armful of evidence spends longer at the bench than one who brings a single item.
 */
@ConfigSerializable
public record ScannerAnalysisSettings(
        @Setting("ticks-per-clue") int ticksPerClue,
        @Setting("minimum-ticks") int minimumTicks,
        @Setting("working-sound") @Required @NotNull String workingSound,
        @Setting("working-sound-interval-ticks") int workingSoundIntervalTicks,
        @Setting("working-sound-volume") float workingSoundVolume,
        @Setting("working-sound-pitch") float workingSoundPitch,
        @Setting("complete-sound") @Required @NotNull String completeSound,
        @Setting("complete-sound-volume") float completeSoundVolume,
        @Setting("complete-sound-pitch") float completeSoundPitch,
        @Setting("actionbar-line") @Required @NotNull String actionBarLine,
        @Setting("actionbar-bar-length") int actionBarLength
) implements SoundSettings {

    private static final int DEFAULT_WORKING_SOUND_INTERVAL_TICKS = 10;
    private static final int DEFAULT_ACTION_BAR_LENGTH = 20;
    private static final int MAXIMUM_ACTION_BAR_LENGTH = 64;

    public ScannerAnalysisSettings {
        // A run is never shorter than a tick, however it is configured.
        ticksPerClue = Math.max(1, ticksPerClue);
        minimumTicks = Math.max(1, minimumTicks);
        workingSoundIntervalTicks = workingSoundIntervalTicks > 0 ? workingSoundIntervalTicks : DEFAULT_WORKING_SOUND_INTERVAL_TICKS;
        workingSoundVolume = workingSoundVolume > 0.0F ? workingSoundVolume : 1.0F;
        workingSoundPitch = workingSoundPitch > 0.0F ? workingSoundPitch : 1.0F;
        completeSoundVolume = completeSoundVolume > 0.0F ? completeSoundVolume : 1.0F;
        completeSoundPitch = completeSoundPitch > 0.0F ? completeSoundPitch : 1.0F;
        actionBarLength = actionBarLength > 0 ? Math.min(actionBarLength, MAXIMUM_ACTION_BAR_LENGTH) : DEFAULT_ACTION_BAR_LENGTH;
    }

    /** Whether a sound repeats while the analysis runs; blank in the file switches it off. */
    public boolean playsWorkingSound() {
        return SoundKeys.of(workingSound).isPresent();
    }

    /** Whether a sound plays when the analysis finishes; blank in the file switches it off. */
    public boolean playsCompleteSound() {
        return SoundKeys.of(completeSound).isPresent();
    }

    @Override
    public @NotNull Map<String, String> soundKeys() {
        return SoundSettings.ordered("working-sound", workingSound, "complete-sound", completeSound);
    }


    /** Whether an action bar shows while the analysis runs; blank in the file switches it off. */
    public boolean showsActionBar() {
        return !actionBarLine.isBlank();
    }

    /**
     * How long a batch of the given size should take: the time per clue for each of them, never
     * shorter than the minimum.
     */
    public long durationTicks(int clueCount) {
        return Math.max(minimumTicks, (long) ticksPerClue * Math.max(1, clueCount));
    }

}
