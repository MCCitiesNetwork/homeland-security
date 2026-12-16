package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/wanted-stars-config.yml}, as Configurate reads them.
 * {@link WantedStarsConfig} is built from this and is what the plugin uses; what each setting does
 * is written above it in the file.
 */
@ConfigSerializable
public record WantedStarsSettings(
        @Setting("enabled") boolean enabled,
        @Setting("points-per-star") int pointsPerStar,
        @Setting("maximum-stars") int maximumStars,
        @Setting("star") @Required @NotNull String star,
        @Setting("none") @Required @NotNull String none
) {

    public WantedStarsSettings {
    }
}
