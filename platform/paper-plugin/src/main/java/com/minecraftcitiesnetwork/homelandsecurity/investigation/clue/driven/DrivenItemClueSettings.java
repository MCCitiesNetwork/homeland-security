package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/driven-clues/} files, as Configurate reads them.
 * {@link DrivenItemClueDtoImp} is built from this and is what the plugin uses; what each setting
 * does is written above it in the file.
 */
@ConfigSerializable
public record DrivenItemClueSettings(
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
        @Setting("trigger-attack-type") @Required @NotNull String triggerAttackType,
        @Setting("trigger-materials") @Required @NotNull List<String> triggerMaterials
) {
}
