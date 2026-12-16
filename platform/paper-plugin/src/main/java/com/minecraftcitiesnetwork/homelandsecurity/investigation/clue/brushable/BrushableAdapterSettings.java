package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;

@ConfigSerializable
public record BrushableAdapterSettings(
        @Setting("red-glow-color") int redGlowColor,
        @Setting("green-glow-color") int greenGlowColor,
        @Setting("blue-glow-color") int blueGlowColor,
        @Setting("transform-scale-x") float transformScaleX,
        @Setting("transform-scale-y") float transformScaleY,
        @Setting("transform-scale-z") float transformScaleZ
) implements Dto {
}
