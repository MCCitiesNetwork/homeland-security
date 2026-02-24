package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

@Configurable(name = "GeneratedBrushableAdapterConfig")
public class BrushableAdapterConfig implements Dto {

    @ConfigValue(fieldName = "red-glow-color", comment = "The red rgb glow color value on brushable objects.")
    private final int redGlowColor;
    @ConfigValue(fieldName = "green-glow-color", comment = "The green rgb glow color value on brushable objects.")
    private final int greenGlowColor;
    @ConfigValue(fieldName = "blue-glow-color", comment = "The blue rgb glow color value on brushable objects.")
    private final int blueGlowColor;

    @ConfigValue(fieldName = "transform-scale-x", comment = "The scale factor for the x axis transformation on brushable displays.")
    private final double transformScaleX;
    @ConfigValue(fieldName = "transform-scale-y", comment = "The scale factor for the y axis transformation on brushable displays.")
    private final double transformScaleY;
    @ConfigValue(fieldName = "transform-scale-z", comment = "The scale factor for the z axis transformation on brushable displays.")
    private final double transformScaleZ;

    public BrushableAdapterConfig(
            int redGlowColor,
            int greenGlowColor,
            int blueGlowColor,
            double transformScaleX,
            double transformScaleY,
            double transformScaleZ
    ) {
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
        return (float) transformScaleX;
    }
    public float getTransformScaleY() {
        return (float) transformScaleY;
    }
    public float getTransformScaleZ() {
        return (float) transformScaleZ;
    }
}
