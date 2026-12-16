package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

public interface DrivenItemDto extends Dto {

    /** The material's name, or empty for a Nexo item, which takes its look from Nexo. */
    @NotNull Optional<String> itemMaterial();

    /** The name in MiniMessage, or empty for a Nexo item. */
    @NotNull Optional<String> itemNameMiniMessage();

    @NotNull List<String> itemLoreMiniMessage();

    boolean isEnchanted();

    @NotNull ItemStack itemStack();

    /** The Nexo item this one is, or empty for a plain item. */
    @NotNull Optional<String> nexoIdentifier();

    /**
     * The name and description authored for the thing this item represents, keyed by
     * {@code namespace:key}. Distinct from the item's own display name and lore: a clue is
     * described to a detective as "Blood from the murder victim", while the item in hand is just
     * "Blood".
     */
    @NotNull KeyedDescribable keyedDescribable();
}
