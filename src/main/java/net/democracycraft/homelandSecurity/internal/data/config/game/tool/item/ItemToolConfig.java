package net.democracycraft.homelandSecurity.internal.data.config.game.tool.item;

import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemDtoImp;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public abstract class ItemToolConfig extends DrivenItemDtoImp {

    public ItemToolConfig(
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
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
