package net.democracycraft.homelandSecurity.internal.driven;

import net.democracycraft.homelandSecurity.api.driven.DrivenItem;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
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

    private final Material material;
    private final Component name;
    private final List<Component> lore;
    private final boolean enchanted;
    protected final DrivenItemDto itemDto;

    public DrivenItemImp(@NotNull DrivenItemDto dto) {
        this.material = Material.getMaterial(dto.getItemMaterial());
        this.itemDto = dto;
        if (this.material == null) {
            throw new IllegalArgumentException("Invalid material: " + dto.getItemMaterial());
        }
        this.name = MiniMessageUtil.parseOrPlain(dto.getItemNameMiniMessage());
        this.lore = dto.getItemLoreMiniMessage().stream()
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
    public @NotNull Material getMaterial() {
        return material;
    }

    @Override
    public @NotNull Component getName() {
        return name;
    }

    @Override
    public @NotNull List<Component> getLore() {
        return lore;
    }

    @Override
    public boolean isEnchanted() {
        return enchanted;
    }
}

