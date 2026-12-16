package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/tool-configs/baton-config.yml}, as Configurate reads them.
 * {@link BatonToolConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record BatonToolSettings(
        @Setting("description-mini-message") @Required @NotNull String descriptionMiniMessage,
        @Setting("name-mini-message") @Required @NotNull String nameMiniMessage,
        @Setting("namespace") @Required @NotNull String namespace,
        @Setting("key") @Required @NotNull String key,
        @Setting("item-material") @Required @NotNull String itemMaterial,
        @Setting("item-name-mini-message") @Required @NotNull String itemNameMiniMessage,
        @Setting("item-lore-mini-message") @Required @NotNull List<String> itemLoreMiniMessage,
        @Setting("enchanted") boolean enchanted,
        @Setting("custom-model-data-component-tags") @Required @NotNull List<String> customModelDataComponentStrings,
        @Setting("nexo-identifier") @Required @NotNull String nexoIdentifier,
        @Setting("effect-types") @Required @NotNull List<String> effectTypeIdentifiers,
        @Setting("max-stack-limit") int maxStackLimit,
        @Setting("effect-duration-millis") double effectDurationMillis
) {
}
