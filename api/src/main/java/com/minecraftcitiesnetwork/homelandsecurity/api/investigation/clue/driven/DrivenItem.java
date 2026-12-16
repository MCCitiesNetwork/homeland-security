package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface DrivenItem{

    @NotNull ItemStack createItemStack();

    @NotNull Material material();

    @NotNull Component name();

    @NotNull List<Component> lore();

    boolean isEnchanted();
}

