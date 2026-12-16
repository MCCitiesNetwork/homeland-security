package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/** A clue that is an item a player owned, such as the weapon left at a scene. */
public interface ItemClue extends OwnedClue<ItemClueDto> {

    /** The item, as the detective finds it. */
    @NotNull ItemStack item();
}
