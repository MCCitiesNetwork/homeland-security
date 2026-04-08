package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemDtoImp;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class ItemToolConfig extends DrivenItemDtoImp {

    public ItemToolConfig(
            @Nullable String nexoIdentifier,
            @Nullable String itemMaterial,
            @Nullable String itemNameMiniMessage,
            @Nullable List<String> itemLoreMiniMessage,
            boolean enchanted,
            @Nullable List<String> customModelDataComponentStrings,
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
}
