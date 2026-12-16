package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItem;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemDto;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.stream.Collectors;

public abstract class DrivenItemImp implements DrivenItem {

    private final @NotNull Material material;
    private final @NotNull Component name;
    private final @NotNull List<Component> lore;
    private final boolean enchanted;
    protected final @NotNull DrivenItemDto itemDto;

    public DrivenItemImp(@NotNull DrivenItemDto dto) {
        String materialName = dto.itemMaterial().orElseThrow(() -> new IllegalArgumentException("Invalid material: none"));
        Material found = Material.getMaterial(materialName);
        if (found == null) {
            throw new IllegalArgumentException("Invalid material: " + materialName);
        }
        this.material = found;
        this.itemDto = dto;
        this.name = dto.itemNameMiniMessage().map(MiniMessageUtil::parseOrPlain).orElseGet(Component::empty);
        this.lore = dto.itemLoreMiniMessage().stream()
                .map(MiniMessageUtil::parseOrPlain)
                .collect(Collectors.toList());
        this.enchanted = dto.isEnchanted();
    }

    @Override
    public @NotNull ItemStack createItemStack() {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            meta.lore(lore);
            if (enchanted) {
                meta.addEnchant(Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            itemStack.setItemMeta(meta);
        }
        return itemStack;
    }

    @Override
    public @NotNull Material material() {
        return material;
    }

    @Override
    public @NotNull Component name() {
        return name;
    }

    @Override
    public @NotNull List<Component> lore() {
        return lore;
    }

    @Override
    public boolean isEnchanted() {
        return enchanted;
    }
}

