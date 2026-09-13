package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/tool-configs/pepperspray-config.yml}, as Configurate reads
 * them. {@link PepperSprayToolConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record PepperSprayToolSettings(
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
        @Setting("sprayDistance") double sprayDistance,
        @Setting("particle") String particle,
        @Setting("particleSpeed") double particleSpeed,
        @Setting("particleCount") int particleCount,
        @Setting("potionEffectTypes") List<String> potionEffectTypes,
        @Setting("effectMultiplier") int effectMultiplier,
        @Setting("effect-duration-millis") double effectDurationMillis,
        @Setting("cooldown-duration-millis") long cooldownDurationMillis
) {
}
