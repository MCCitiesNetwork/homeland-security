package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@Configurable(name = "GeneratedMagnifiedGlassConfig")
public class MagnifiedGlassConfig extends ItemToolConfig {

    public MagnifiedGlassConfig(
            @Nullable String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key
        );
    }

    /**
     * Constructor from generated config.
     *
     * @param config the generated config
     */
    public MagnifiedGlassConfig(@NotNull GeneratedMagnifiedGlassConfig config) {
        super(
                config.getNexoIdentifier(),
                config.getItemMaterial(),
                config.getItemNameMiniMessage(),
                config.getItemLoreMiniMessage(),
                config.isEnchanted(),
                config.getCustomModelDataComponentStrings(),
                config.getNamespace(),
                config.getKey()
        );
    }
}
