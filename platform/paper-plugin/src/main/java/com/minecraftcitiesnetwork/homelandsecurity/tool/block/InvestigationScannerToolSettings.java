package com.minecraftcitiesnetwork.homelandsecurity.tool.block;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/tool-configs/investigation-scanner-config.yml}, as Configurate
 * reads them. {@link InvestigationScannerToolConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationScannerToolSettings(
        @Setting("description-mini-message") @Required @NotNull String descriptionMiniMessage,
        @Setting("name-mini-message") @Required @NotNull String nameMiniMessage,
        @Setting("namespace") @Required @NotNull String namespace,
        @Setting("key") @Required @NotNull String key,
        @Setting("cooldown-duration-millis") long cooldownDurationMillis
) {
}
