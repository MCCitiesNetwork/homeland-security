package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.config.ParticleNames;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;
import java.util.Map;

/**
 * The settings in {@code game-config/tool-configs/pepperspray-config.yml}, as Configurate reads
 * them. {@link PepperSprayToolConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record PepperSprayToolSettings(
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
        @Setting("sprayDistance") double sprayDistance,
        @Setting("particle") @Required @NotNull String particle,
        @Setting("particleSpeed") double particleSpeed,
        @Setting("particleCount") int particleCount,
        @Setting("potionEffectTypes") @Required @NotNull List<String> potionEffectTypes,
        @Setting("effectMultiplier") int effectMultiplier,
        @Setting("effect-duration-millis") double effectDurationMillis,
        @Setting("cooldown-duration-millis") long cooldownDurationMillis
) implements ParticleNames.Settings {

    @Override
    public @NotNull Map<String, String> particleNames() {
        return Map.of("particle", particle);
    }
}
