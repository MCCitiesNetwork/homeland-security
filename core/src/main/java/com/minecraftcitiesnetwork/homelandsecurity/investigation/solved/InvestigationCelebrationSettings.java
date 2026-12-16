package com.minecraftcitiesnetwork.homelandsecurity.investigation.solved;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.List;
import java.util.Map;

/**
 * The settings in {@code game-config/investigation-celebration-config.yml}, as Configurate reads
 * them. {@link InvestigationCelebrationConfig} is built from this and is what the plugin uses; what
 * each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationCelebrationSettings(
        @Setting("solve-sound") @Required @NotNull String solveSound,
        @Setting("solve-sound-volume") double solveSoundVolume,
        @Setting("solve-sound-pitch") double solveSoundPitch,
        @Setting("solve-actionbar-minimessage") @Required @NotNull String solveActionBarMiniMessage,
        @Setting("firework-count") int fireworkCount,
        @Setting("firework-colors") @Required @NotNull List<String> fireworkColors,
        @Setting("firework-types") @Required @NotNull List<String> fireworkTypes,
        @Setting("firework-power") int fireworkPower
) implements SoundSettings {

    @Override
    public @NotNull Map<String, String> soundKeys() {
        return SoundSettings.ordered("solve-sound", solveSound);
    }
}
