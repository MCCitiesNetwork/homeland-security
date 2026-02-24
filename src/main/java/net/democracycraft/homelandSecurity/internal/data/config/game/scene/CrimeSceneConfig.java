package net.democracycraft.homelandSecurity.internal.data.config.game.scene;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.api.data.Dto;

public abstract class CrimeSceneConfig implements Dto {

    @ConfigValue(fieldName = "size-x", comment = "The size of the crime scene area in the X direction.")
    private final int sizeX;
    @ConfigValue(fieldName = "size-y", comment = "The size of the crime scene area in the Y direction.")
    private final int sizeY;
    @ConfigValue(fieldName = "size-z", comment = "The size of the crime scene area in the Z direction.")
    private final int sizeZ;

    public CrimeSceneConfig(int sizeX, int sizeY, int sizeZ) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
    }

    public int getSizeX() {
        return sizeX;
    }

    public int getSizeY() {
        return sizeY;
    }

    public int getSizeZ() {
        return sizeZ;
    }
}
