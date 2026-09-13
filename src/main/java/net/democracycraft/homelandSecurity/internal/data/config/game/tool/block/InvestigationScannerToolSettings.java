package net.democracycraft.homelandSecurity.internal.data.config.game.tool.block;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/tool-configs/investigation-scanner-config.yml}, as Configurate
 * reads them. {@link InvestigationScannerToolConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationScannerToolSettings(
        @Setting("description-mini-message") String descriptionMiniMessage,
        @Setting("name-mini-message") String nameMiniMessage,
        @Setting("namespace") String namespace,
        @Setting("key") String key,
        @Setting("cooldown-duration-millis") long cooldownDurationMillis
) {
}
