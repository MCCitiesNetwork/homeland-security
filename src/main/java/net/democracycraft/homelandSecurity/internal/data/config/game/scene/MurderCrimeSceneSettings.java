package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/murder-crime-scene-config.yml}, as Configurate reads them.
 * {@link MurderCrimeSceneConfig} is built from this and is what the plugin uses; what each setting
 * does is written above it in the file.
 */
@ConfigSerializable
public record MurderCrimeSceneSettings(
        @Setting("scene-size") int sceneSize,
        @Setting("clue-generation-radius") int clueGenerationRadius,
        @Setting("clue-generation-y-tolerance") int clueGenerationYTolerance,
        @Setting("clue-generation-excluded-blocks") List<String> clueGenerationExcludedBlocks,
        @Setting("show-clues-to-perpetrators") boolean showCluesToPerpetrators
) {
}
