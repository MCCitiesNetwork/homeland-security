package net.democracycraft.homelandSecurity.api.driven;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface DrivenItem{

    @NotNull ItemStack createItemStack();

    @NotNull Material getMaterial();

    @NotNull Component getName();

    @NotNull List<Component> getLore();

    boolean isEnchanted();
}

