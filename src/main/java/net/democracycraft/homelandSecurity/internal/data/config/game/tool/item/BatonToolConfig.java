package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.PlayerEffectToolConfig;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@Configurable(name = "GeneratedBatonToolConfig")
public class BatonToolConfig extends ItemToolConfig implements PlayerEffectToolConfig {

    @ConfigValue(fieldName = "effect-types", comment = "Potion effect types applied by the baton when it hits a player. Use minecraft:slowness for the classic baton effect.")
    private final List<String> effectTypeIdentifiers;

    @ConfigValue(fieldName = "max-stack-limit", comment = "Maximum number of baton stacks that can be accumulated on a player.")
    private final int maxStackLimit;
    private final double effectDurationMillis;

    public BatonToolConfig(
            @Nullable String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull List<String> effectTypeIdentifiers,
            int maxStackLimit,
            double effectDurationMillis
    ) {
        super(nexoIdentifier, itemMaterial, itemNameMiniMessage, itemLoreMiniMessage, enchanted, customModelDataComponentStrings, namespace, key);
        this.effectTypeIdentifiers = effectTypeIdentifiers;
        this.maxStackLimit = Math.max(1, maxStackLimit);
        this.effectDurationMillis = effectDurationMillis;
    }

    public BatonToolConfig(@NotNull GeneratedBatonToolConfig config) {
        this(
                config.getNexoIdentifier(),
                config.getItemMaterial(),
                config.getItemNameMiniMessage(),
                config.getItemLoreMiniMessage(),
                config.isEnchanted(),
                config.getCustomModelDataComponentStrings(),
                config.getNamespace(),
                config.getKey(),
                config.getEffectTypeIdentifiers(),
                config.getMaxStackLimit(),
                config.getEffectDurationMillis()
        );
    }

    @Override
    public double getEffectDurationMillis() {
        return effectDurationMillis;
    }

    public int getMaxStackLimit() {
        return maxStackLimit;
    }

    public @NotNull List<PotionEffectType> getEffectTypes() {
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


