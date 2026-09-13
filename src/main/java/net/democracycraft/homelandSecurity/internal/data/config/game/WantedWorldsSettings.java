package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/wanted-worlds-config.yml}, as Configurate reads them.
 * {@link WantedWorldsConfig} is built from this and is what the plugin uses; what each setting does
 * is written above it in the file.
 */
@ConfigSerializable
public record WantedWorldsSettings(
        @Setting("blacklisted-worlds") List<String> blacklistedWorlds,
        @Setting("minimum-wanted-level") int minimumWantedLevel,
        @Setting("ejection-world") String ejectionWorld
) {
}
