package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.List;

public class MagnifiedGlassConfig extends ItemToolConfig {

    @Serial
    private static final long serialVersionUID = 1L;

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
    public MagnifiedGlassConfig(@NotNull MagnifiedGlassSettings settings) {
        super(
                settings.nexoIdentifier(),
                settings.itemMaterial(),
                settings.itemNameMiniMessage(),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key()
        );
    }
}
