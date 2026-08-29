package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.api.data.Dto;

public abstract class CrimeSceneConfig implements Dto {

    @ConfigValue(fieldName = "scene-size", comment = "Half extent of the crime scene box in blocks, applied on every axis. The scene border and entry detection span twice this value.")
    private final int sceneSize;

    public CrimeSceneConfig(int sceneSize) {
        this.sceneSize = sceneSize;
    }

    /**
     * Half extent of the scene box in blocks; floored to 1 so a missing key can never produce a
     * zero-sized, unenterable scene.
     */
    public int getSceneSize() {
        return Math.max(1, sceneSize);
    }
}
