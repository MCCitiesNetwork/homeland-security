package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/surrender-config.yml}, as Configurate reads them.
 * {@link SurrenderConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record SurrenderSettings(
        @Setting("enabled") boolean enabled,
        @Setting("sentence-multiplier") double sentenceMultiplier,
        @Setting("minimum-sentence-minutes") int minimumSentenceMinutes,
        @Setting("allow-fugitives") boolean allowFugitives,
        @Setting("reason") @Required @NotNull String reason
) {

    public SurrenderSettings {
    }
}
