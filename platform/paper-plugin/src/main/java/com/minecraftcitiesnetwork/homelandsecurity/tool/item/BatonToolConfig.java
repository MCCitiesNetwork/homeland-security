package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.tool.PlayerEffectToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("serial")
public final class BatonToolConfig extends ItemToolConfig implements PlayerEffectToolConfig {

    private final @NotNull List<String> effectTypeIdentifiers;

    private final int maxStackLimit;
    private final double effectDurationMillis;

    public BatonToolConfig(
            @NotNull String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String nameMiniMessage,
            @NotNull String descriptionMiniMessage,
            @NotNull List<String> effectTypeIdentifiers,
            int maxStackLimit,
            double effectDurationMillis
    ) {
        super(nexoIdentifier, itemMaterial, itemNameMiniMessage, itemLoreMiniMessage, enchanted, customModelDataComponentStrings,
            namespace, key, nameMiniMessage, descriptionMiniMessage);
        this.effectTypeIdentifiers = effectTypeIdentifiers;
        this.maxStackLimit = Math.max(1, maxStackLimit);
        this.effectDurationMillis = effectDurationMillis;
    }

    public BatonToolConfig(@NotNull BatonToolSettings settings) {
        this(
                settings.nexoIdentifier(),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemMaterial, settings::nexoIdentifier, "item-material",
                        settings.namespace(), settings.key()),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemNameMiniMessage, settings::nexoIdentifier, "item-name-mini-message",
                        settings.namespace(), settings.key()),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key(),
                settings.nameMiniMessage(),
                settings.descriptionMiniMessage(),
                settings.effectTypeIdentifiers(),
                settings.maxStackLimit(),
                settings.effectDurationMillis()
        );
    }

    @Override
    public double effectDurationMillis() {
        return effectDurationMillis;
    }

    public int maxStackLimit() {
        return maxStackLimit;
    }

    public @NotNull List<PotionEffectType> effectTypes() {
        List<PotionEffectType> effectTypes = new ArrayList<>();
        Registry<PotionEffectType> registry = Registry.POTION_EFFECT_TYPE;

        for (String effectTypeIdentifier : effectTypeIdentifiers) {
            NamespacedKey key = NamespacedKey.fromString(effectTypeIdentifier);
            PotionEffectType effectType = key == null ? null : registry.get(key);
            if (effectType == null) {
                throw new IllegalArgumentException("Invalid potion effect type for baton: " + effectTypeIdentifier + " in: " + this.getClass());
            }
            effectTypes.add(effectType);
        }

        return effectTypes;
    }
}


