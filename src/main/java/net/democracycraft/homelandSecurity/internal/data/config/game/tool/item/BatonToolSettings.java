package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/tool-configs/baton-config.yml}, as Configurate reads them.
 * {@link BatonToolConfig} is built from this and is what the plugin uses; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record BatonToolSettings(
        @Setting("description-mini-message") String descriptionMiniMessage,
        @Setting("name-mini-message") String nameMiniMessage,
        @Setting("namespace") String namespace,
        @Setting("key") String key,
        @Setting("item-material") String itemMaterial,
        @Setting("item-name-mini-message") String itemNameMiniMessage,
        @Setting("item-lore-mini-message") List<String> itemLoreMiniMessage,
        @Setting("enchanted") boolean enchanted,
        @Setting("custom-model-data-component-tags") List<String> customModelDataComponentStrings,
        @Setting("nexo-identifier") String nexoIdentifier,
        @Setting("effect-types") List<String> effectTypeIdentifiers,
        @Setting("max-stack-limit") int maxStackLimit,
        @Setting("effect-duration-millis") double effectDurationMillis
) {
}
