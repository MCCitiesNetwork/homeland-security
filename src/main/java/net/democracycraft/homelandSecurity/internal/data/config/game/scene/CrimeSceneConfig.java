package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import net.democracycraft.homelandSecurity.api.data.Dto;

import java.io.Serial;

public abstract class CrimeSceneConfig implements Dto {

    @Serial
    private static final long serialVersionUID = 1L;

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
