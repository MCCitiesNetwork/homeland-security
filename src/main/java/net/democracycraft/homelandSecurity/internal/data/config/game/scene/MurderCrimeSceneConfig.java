package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;

@Configurable(name = "GeneratedMurderCrimeSceneConfig")
public class MurderCrimeSceneConfig extends CrimeSceneConfig{

    @ConfigValue(fieldName = "clue-generation-radius")
    private final int clueGenerationRadius;
    @ConfigValue(fieldName = "clue-generation-y-tolerance")
    private final int clueGenerationYTolerance;

    public MurderCrimeSceneConfig(int sizeX, int sizeY, int sizeZ, int clueGenerationRadius, int clueGenerationYTolerance) {
        super(sizeX, sizeY, sizeZ);
        this.clueGenerationRadius = clueGenerationRadius;
        this.clueGenerationYTolerance = clueGenerationYTolerance;
    }

    public MurderCrimeSceneConfig(@NotNull GeneratedMurderCrimeSceneConfig config){
        super(
                config.getSizeX(),
                config.getSizeY(),
                config.getSizeZ()
        );
        this.clueGenerationRadius = config.getClueGenerationRadius();
        this.clueGenerationYTolerance = config.getClueGenerationYTolerance();
    }

    public int getClueGenerationRadius() {
        return clueGenerationRadius;
    }

    public int getClueGenerationYTolerance() {
        return clueGenerationYTolerance;
    }
}
