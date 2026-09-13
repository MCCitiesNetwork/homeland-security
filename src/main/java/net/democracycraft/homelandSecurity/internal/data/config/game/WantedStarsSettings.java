package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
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
        @Setting("star") String star,
        @Setting("none") String none
) {
}
