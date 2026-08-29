package net.democracycraft.homelandSecurity.internal.data.driven;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.data.driven.DrivenItemDto;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Configurable(name = "GeneratedDrivenItemDto")
public class DrivenItemDtoImp extends KeyedDescribableConfig implements DrivenItemDto {

    public static final Map<DrivenItemDtoImp, ItemStack> ITEM_STACK_CACHE = new ConcurrentHashMap<>();

    /**
     * Drops every cached item stack. Called when tools reload so stacks built from previous
     * config values cannot be served to the rebuilt tools.
     */
    public static void clearItemStackCache() {
        ITEM_STACK_CACHE.clear();
    }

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
    @ConfigValue(fieldName = "nexo-identifier", comment = "If this item is a Nexo item, if present, the other fields will be ignored")
    protected final String nexoIdentifier;


    public DrivenItemDtoImp(
            @Nullable String rawNexoIdentifier,
            @Nullable String itemMaterial,
            @Nullable String itemNameMiniMessage,
            @Nullable List<String> itemLoreMiniMessage,
            boolean enchanted,
            @Nullable List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        this(blankToNull(rawNexoIdentifier), itemMaterial, itemNameMiniMessage, itemLoreMiniMessage,
                enchanted, customModelDataComponentStrings, namespace, key, null);
    }

    private static @Nullable String blankToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private DrivenItemDtoImp(
            @Nullable String nexoIdentifier,
            @Nullable String itemMaterial,
            @Nullable String itemNameMiniMessage,
            @Nullable List<String> itemLoreMiniMessage,
            boolean enchanted,
            @Nullable List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @Nullable Void normalizedMarker
    ) {
        super(
                (nexoIdentifier != null) ? namespace : (itemLoreMiniMessage != null ? String.join("\n", itemLoreMiniMessage) : ""),
                (nexoIdentifier != null) ? key : (itemNameMiniMessage != null ? itemNameMiniMessage : ""),
                namespace,
                key
        );
        if (nexoIdentifier == null) {
            if (itemMaterial == null) throw new IllegalArgumentException("field item-material is missing or null in " + namespace + ":" + key);
            if (itemNameMiniMessage == null) throw new IllegalArgumentException("field item-name-mini-message is missing or null in " + namespace + ":" + key);

            this.itemMaterial = itemMaterial;
            this.itemNameMiniMessage = itemNameMiniMessage;
            this.itemLoreMiniMessage = itemLoreMiniMessage != null ? itemLoreMiniMessage : List.of();
            this.enchanted = enchanted;
            this.customModelDataComponentStrings = customModelDataComponentStrings != null ? customModelDataComponentStrings : List.of();
            this.nexoIdentifier = null;
        } else {
            this.itemMaterial = null;
            this.itemNameMiniMessage = null;
            this.itemLoreMiniMessage = List.of();
            this.enchanted = false;
            this.customModelDataComponentStrings = List.of();
            this.nexoIdentifier = nexoIdentifier;
        }
    }

    @Override
    public @Nullable String getItemMaterial() {
        return itemMaterial;
    }

    @Override
    public @Nullable String getItemNameMiniMessage() {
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


        if(ITEM_STACK_CACHE.containsKey(this)){
            return ITEM_STACK_CACHE.get(this);
        }

        if(nexoIdentifier != null) {
            var itemOpt = HomelandSecurityApi
                    .getInstance()
                    .getNexoService()
                    .getNexoItem(nexoIdentifier);

            if(itemOpt.isPresent()) {
                var itemStack = itemOpt.get();
                // Tool dispatch requires pdc.has(key): a Nexo item without the stamp is inert.
                var nexoMeta = itemStack.getItemMeta();
                if (nexoMeta != null) {
                    nexoMeta.getPersistentDataContainer().set(new NamespacedKey(getNamespace(), getKey()), PersistentDataType.BYTE, (byte) 1);
                    itemStack.setItemMeta(nexoMeta);
                }
                ITEM_STACK_CACHE.put(this, itemStack);
                return itemStack;
            }
        }

        Material material = findMaterial();

        ItemStack itemStack = new ItemStack(material);

        List<Component> newLore = itemLoreMiniMessage != null
                ? itemLoreMiniMessage.stream()
                    .map(MiniMessageUtil::parseOrPlain)
                    .toList()
                : List.of();

        Component itemName = MiniMessageUtil.parseOrPlain(itemNameMiniMessage);

        var meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.displayName(itemName);
            meta.lore(newLore);
            meta.getPersistentDataContainer().set(new NamespacedKey(getNamespace(),getKey()), PersistentDataType.BYTE, (byte)1);
            if (enchanted) {
                meta.setEnchantmentGlintOverride(true);
            }
            if (customModelDataComponentStrings != null && !customModelDataComponentStrings.isEmpty()) {
                meta.getCustomModelDataComponent().setStrings(customModelDataComponentStrings);
            }
            itemStack.setItemMeta(meta);
        }

        ITEM_STACK_CACHE.put(this, itemStack);
        return itemStack;
    }

    @Override
    public @Nullable String getNexoIdentifier() {
        return nexoIdentifier;
    }

    private @NotNull Material findMaterial() {
         var material = Material.getMaterial(itemMaterial);

         if (material == null) throw new IllegalArgumentException("Invalid material: " + itemMaterial);

        return material ;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        DrivenItemDtoImp that = (DrivenItemDtoImp) o;

        // Objects.equals throughout: itemMaterial/itemNameMiniMessage are null for Nexo items.
        return enchanted == that.enchanted
                && Objects.equals(getNamespace(), that.getNamespace())
                && Objects.equals(getKey(), that.getKey())
                && Objects.equals(nexoIdentifier, that.nexoIdentifier)
                && Objects.equals(itemMaterial, that.itemMaterial)
                && Objects.equals(itemNameMiniMessage, that.itemNameMiniMessage)
                && Objects.equals(itemLoreMiniMessage, that.itemLoreMiniMessage)
                && Objects.equals(customModelDataComponentStrings, that.customModelDataComponentStrings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getNamespace(), getKey(), nexoIdentifier, itemMaterial, itemNameMiniMessage,
                itemLoreMiniMessage, enchanted, customModelDataComponentStrings);
    }
}
