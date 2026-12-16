package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/wanted-worlds-config.yml}, as Configurate reads them.
 * {@link WantedWorldsConfig} is built from this and is what the plugin uses; what each setting does
 * is written above it in the file.
 */
@ConfigSerializable
public record WantedWorldsSettings(
        @Setting("blacklisted-worlds") @Required @NotNull List<String> blacklistedWorlds,
        @Setting("minimum-wanted-level") int minimumWantedLevel,
        @Setting("ejection-world") @Required @NotNull String ejectionWorld
) {
}
