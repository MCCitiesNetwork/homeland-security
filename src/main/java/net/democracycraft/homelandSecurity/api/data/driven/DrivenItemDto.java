package net.democracycraft.homelandSecurity.api.data.driven;

import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.driven.DrivenItemDtoImp;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public interface DrivenItemDto extends Dto {

    @Nullable String getItemMaterial();

    @Nullable String getItemNameMiniMessage();

    @NotNull List<String> getItemLoreMiniMessage();

    boolean isEnchanted();

    @NotNull ItemStack getItemStack();

    @Nullable String getNexoIdentifier();

    /**
     * The name and description authored for the thing this item represents, keyed by
     * {@code namespace:key}. Distinct from the item's own display name and lore: a clue is
     * described to a detective as "Blood from the murder victim", while the item in hand is just
     * "Blood".
     */
    @NotNull KeyedDescribable getKeyedDescribable();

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
                null, // no nexo since we are copying the ItemStack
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
