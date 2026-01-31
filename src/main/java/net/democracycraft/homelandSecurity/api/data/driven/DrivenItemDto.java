package net.democracycraft.homelandSecurity.api.data.driven;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemDtoImp;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface DrivenItemDto extends Dto {

    @NotNull String getItemMaterial();

    @NotNull String getItemNameMiniMessage();

    @NotNull List<String> getItemLoreMiniMessage();

    boolean isEnchanted();

    @NotNull ItemStack getItemStack();

    @Contract(value = "_,_,_,_,_,_,_ -> new")
    @NotNull static DrivenItemDto of(
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        return new DrivenItemDtoImp(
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
