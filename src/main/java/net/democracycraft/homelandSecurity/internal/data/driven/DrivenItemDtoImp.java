package net.democracycraft.homelandSecurity.internal.data.driven;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@Configurable(name = "GeneratedDrivenItemDto")
public class DrivenItemDtoImp extends KeyedDescribableConfig implements DrivenItemDto {

    @ConfigValue(fieldName = "item-material", comment = "Material of the item, e.g., DIAMOND_SWORD")
    protected final String itemMaterial;
    @ConfigValue(fieldName = "item-name-mini-message", comment = "MiniMessage formatted name of the item")
    protected final String itemNameMiniMessage;
    @ConfigValue(fieldName = "item-lore-mini-message", comment = "List of MiniMessage formatted lore lines for the item")
    protected final List<String> itemLoreMiniMessage;
    @ConfigValue(fieldName = "enchanted", comment = "Whether the item should have an enchanted appearance")
    protected final boolean enchanted;
    @ConfigValue(fieldName =  "custom-model-data-component-tags", comment = "List of component strings to be used for custom model data")
    protected final List<String> customModelDataComponentStrings;


    public DrivenItemDtoImp(
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        super(
                String.join("\n", itemLoreMiniMessage),
                itemNameMiniMessage,
                namespace,
                key
        );
        this.itemMaterial = itemMaterial;
        this.itemNameMiniMessage = itemNameMiniMessage;
        this.itemLoreMiniMessage = itemLoreMiniMessage;
        this.enchanted = enchanted;
        this.customModelDataComponentStrings = customModelDataComponentStrings;
    }

    @Override
    public @NotNull String getItemMaterial() {
        return itemMaterial;
    }

    @Override
    public @NotNull String getItemNameMiniMessage() {
        return itemNameMiniMessage;
    }

    @Override
    public @NotNull List<String> getItemLoreMiniMessage() {
        return itemLoreMiniMessage;
    }

    @Override
    public boolean isEnchanted() {
        return enchanted;
    }

    @Override
    public @NotNull ItemStack getItemStack() {
        Material material = findMaterial();

        ItemStack itemStack = new ItemStack(material);

        List<Component> newLore = itemLoreMiniMessage.stream()
                .map(MiniMessageUtil::parseOrPlain)
                .toList();

        Component itemName = MiniMessageUtil.parseOrPlain(itemNameMiniMessage);

        var meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.displayName(itemName);
            meta.lore(newLore);
            meta.getPersistentDataContainer().set(new NamespacedKey(getNamespace(),getKey()), PersistentDataType.BYTE, (byte)1);
            meta.getCustomModelDataComponent().setStrings(customModelDataComponentStrings);
            itemStack.setItemMeta(meta);
        }



        return itemStack;
    }

    private @NotNull Material findMaterial() {
         var material = Material.getMaterial(itemMaterial);

         if (material == null) throw new IllegalArgumentException("Invalid material: " + itemMaterial);

        return material ;
    }
}
