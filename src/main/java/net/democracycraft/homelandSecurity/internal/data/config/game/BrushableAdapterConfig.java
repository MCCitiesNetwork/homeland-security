package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.api.data.Dto;

@ConfigSerializable
public record BrushableAdapterConfig(
        @Setting("red-glow-color") int redGlowColor,
        @Setting("green-glow-color") int greenGlowColor,
        @Setting("blue-glow-color") int blueGlowColor,
        @Setting("transform-scale-x") double transformScaleX,
        @Setting("transform-scale-y") double transformScaleY,
        @Setting("transform-scale-z") double transformScaleZ
) implements Dto {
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
