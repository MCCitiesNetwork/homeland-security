package net.democracycraft.homelandSecurity.internal.data.driven;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.List;

/**
 * The settings in {@code game-config/driven-clues/} files, as Configurate reads them.
 * {@link DrivenItemClueDtoImp} is built from this and is what the plugin uses; what each setting
 * does is written above it in the file.
 */
@ConfigSerializable
public record DrivenItemClueSettings(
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
        @Setting("trigger-attack-type") String triggerAttackType,
        @Setting("trigger-materials") List<String> triggerMaterials
) {
}
