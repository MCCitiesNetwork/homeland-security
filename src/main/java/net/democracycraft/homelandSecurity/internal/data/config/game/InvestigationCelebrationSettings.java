package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/investigation-celebration-config.yml}, as Configurate reads
 * them. {@link InvestigationCelebrationConfig} is built from this and is what the plugin uses; what
 * each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationCelebrationSettings(
        @Setting("solve-sound") String solveSound,
        @Setting("solve-sound-volume") double solveSoundVolume,
        @Setting("solve-sound-pitch") double solveSoundPitch,
        @Setting("solve-actionbar-minimessage") String solveActionBarMiniMessage,
        @Setting("firework-count") int fireworkCount,
        @Setting("firework-colors") List<String> fireworkColors,
        @Setting("firework-types") List<String> fireworkTypes,
        @Setting("firework-power") int fireworkPower
) {
}
