package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

@Configurable(name = "GeneratedBrushableAdapterConfig")
public class BrushableAdapterConfig implements Dto {

    @ConfigValue(fieldName = "red-glow-color")
    private final int redGlowColor;
    @ConfigValue(fieldName = "green-glow-color")
    private final int greenGlowColor;
    @ConfigValue(fieldName = "blue-glow-color")
    private final int blueGlowColor;

    @ConfigValue(fieldName = "transform-scale-x")
    private final float transformScaleX;
    @ConfigValue(fieldName = "transform-scale-y")
    private final float transformScaleY;
    @ConfigValue(fieldName = "transform-scale-z")
    private final float transformScaleZ;

    public BrushableAdapterConfig(int redGlowColor,
                                  int greenGlowColor,
                                  int blueGlowColor,
                                  float transformScaleX,
                                  float transformScaleY,
                                  float transformScaleZ) {
        this.redGlowColor = redGlowColor;
        this.greenGlowColor = greenGlowColor;
        this.blueGlowColor = blueGlowColor;
        this.transformScaleX = transformScaleX;
        this.transformScaleY = transformScaleY;
        this.transformScaleZ = transformScaleZ;
    }

    public BrushableAdapterConfig(@NotNull GeneratedBrushableAdapterConfig config){
        this.redGlowColor = config.getRedGlowColor();
        this.greenGlowColor = config.getGreenGlowColor();
        this.blueGlowColor = config.getBlueGlowColor();
        this.transformScaleX = config.getTransformScaleX();
        this.transformScaleY = config.getTransformScaleY();
        this.transformScaleZ = config.getTransformScaleZ();
    }

    public int getRedGlowColor() {
        return redGlowColor;
    }
    public int getGreenGlowColor() {
        return greenGlowColor;
    }
    public int getBlueGlowColor() {
        return blueGlowColor;
    }
    public float getTransformScaleX() {
        return transformScaleX;
    }
    public float getTransformScaleY() {
        return transformScaleY;
    }
    public float getTransformScaleZ() {
        return transformScaleZ;
    }
}
