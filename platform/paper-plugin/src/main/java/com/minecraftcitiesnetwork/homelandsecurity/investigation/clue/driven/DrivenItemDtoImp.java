package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven;

import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemDto;
import com.minecraftcitiesnetwork.homelandsecurity.config.KeyedDescribableConfig;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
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
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@SuppressWarnings("serial")
public class DrivenItemDtoImp extends KeyedDescribableConfig implements DrivenItemDto {

    public static final @NotNull Map<DrivenItemDtoImp, ItemStack> ITEM_STACK_CACHE = new ConcurrentHashMap<>();

    /**
     * Drops every cached item stack. Called when tools reload so stacks built from previous
     * config values cannot be served to the rebuilt tools.
     */
    public static void clearItemStackCache() {
        ITEM_STACK_CACHE.clear();
    }

    protected final @Nullable String itemMaterial;
    protected final @Nullable String itemNameMiniMessage;
    protected final @NotNull List<String> itemLoreMiniMessage;
    protected final boolean enchanted;
    protected final @NotNull List<String> customModelDataComponentStrings;
    protected final @Nullable String nexoIdentifier;


    /**
     * @param rawNexoIdentifier the Nexo item to use instead of the item described by the other fields,
     *                          as the clue files write it; blank, as {@code ''} in the files, means no
     *                          Nexo item
     */
    public DrivenItemDtoImp(
            @NotNull String rawNexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key
    ) {
        this(rawNexoIdentifier, itemMaterial, itemNameMiniMessage, itemLoreMiniMessage, enchanted,
                customModelDataComponentStrings, namespace, key, "", "");
    }

    /**
     * As above, with the name and description the item's own file writes for it. An item with a Nexo
     * item has no name or lore of its own to read them from, and was named by its key and namespace,
     * so a player read "pepper_spray is on cooldown". A blank name or description keeps that.
     *
     * @param nameMiniMessage        what the item is called, as its file says
     * @param descriptionMiniMessage what the item does, as its file says
     */
    public DrivenItemDtoImp(
            @NotNull String rawNexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String nameMiniMessage,
            @NotNull String descriptionMiniMessage
    ) {
        super(
                !descriptionMiniMessage.isBlank() ? descriptionMiniMessage
                        : rawNexoIdentifier.isBlank() ? String.join("\n", itemLoreMiniMessage) : namespace,
                !nameMiniMessage.isBlank() ? nameMiniMessage
                        : rawNexoIdentifier.isBlank() ? itemNameMiniMessage : key,
                namespace,
                key
        );
        if (rawNexoIdentifier.isBlank()) {
            this.itemMaterial = itemMaterial;
            this.itemNameMiniMessage = itemNameMiniMessage;
            this.itemLoreMiniMessage = itemLoreMiniMessage;
            this.enchanted = enchanted;
            this.customModelDataComponentStrings = customModelDataComponentStrings;
            this.nexoIdentifier = null;
        } else {
            this.itemMaterial = null;
            this.itemNameMiniMessage = null;
            this.itemLoreMiniMessage = List.of();
            this.enchanted = false;
            this.customModelDataComponentStrings = List.of();
            this.nexoIdentifier = rawNexoIdentifier;
        }
    }

    /**
     * Reads a value out of a settings record, where a key an operator left blank is empty. A tool that
     * is a Nexo item needs no material or name, since {@link #itemStack()} takes it from Nexo, so it
     * reads as blank there; a plain item that lacks one is refused, as it always was. A driven clue
     * never uses Nexo: see {@code DrivenItemClueDtoImp.toDrivenItemClue}.
     *
     * @param value           reads the setting
     * @param nexoIdentifier  reads the settings' Nexo identifier, where blank means none
     * @param field           the key's name, for the refusal
     */
    public static @NotNull String presentUnlessNexo(@NotNull Supplier<String> value, @NotNull Supplier<String> nexoIdentifier,
                                                    @NotNull String field, @NotNull String namespace, @NotNull String key) {
        String read = value.get();
        if (!read.isBlank()) {
            return read;
        }
        String nexo = nexoIdentifier.get();
        if (nexo.isBlank()) {
            throw new IllegalArgumentException("field " + field + " is missing or null in " + namespace + ":" + key);
        }
        return "";
    }

    /** The material's name, or empty for a Nexo item, which takes its look from Nexo. */
    @Override
    public @NotNull Optional<String> itemMaterial() {
        return Optional.ofNullable(itemMaterial);
    }

    /** The name in MiniMessage, or empty for a Nexo item. */
    @Override
    public @NotNull Optional<String> itemNameMiniMessage() {
        return Optional.ofNullable(itemNameMiniMessage);
    }

    @Override
    public @NotNull List<String> itemLoreMiniMessage() {
        return itemLoreMiniMessage;
    }

    @Override
    public boolean isEnchanted() {
        return enchanted;
    }

    @Override
    public @NotNull ItemStack itemStack() {


        ItemStack cached = ITEM_STACK_CACHE.get(this);
        if (cached != null) {
            return cached;
        }

        if(nexoIdentifier != null) {
            var itemOpt = HomelandSecurity
                    .instance()
                    .nexoService()
                    .getNexoItem(nexoIdentifier);

            if(itemOpt.isPresent()) {
                var itemStack = itemOpt.get();
                // Tool dispatch requires pdc.has(key): a Nexo item without the stamp is inert.
                var nexoMeta = itemStack.getItemMeta();
                if (nexoMeta != null) {
                    nexoMeta.getPersistentDataContainer().set(new NamespacedKey(namespace(), key()), PersistentDataType.BYTE, (byte) 1);
                    itemStack.setItemMeta(nexoMeta);
                }
                ITEM_STACK_CACHE.put(this, itemStack);
                return itemStack;
            }
        }

        Material material = findMaterial();

        ItemStack itemStack = new ItemStack(material);

        List<Component> newLore = itemLoreMiniMessage.stream()
                .map(MiniMessageUtil::parseOrPlain)
                .toList();

        // A Nexo item whose Nexo lookup failed has no name of its own, and is drawn unnamed.
        Component itemName = itemNameMiniMessage().map(MiniMessageUtil::parseOrPlain).orElse(Component.empty());

        var meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.displayName(itemName);
            meta.lore(newLore);
            meta.getPersistentDataContainer().set(new NamespacedKey(namespace(),key()), PersistentDataType.BYTE, (byte)1);
            if (enchanted) {
                meta.setEnchantmentGlintOverride(true);
            }
            if (!customModelDataComponentStrings.isEmpty()) {
                meta.getCustomModelDataComponent().setStrings(customModelDataComponentStrings);
            }
            itemStack.setItemMeta(meta);
        }

        ITEM_STACK_CACHE.put(this, itemStack);
        return itemStack;
    }

    /** The Nexo item this one is, or empty for a plain item. */
    @Override
    public @NotNull Optional<String> nexoIdentifier() {
        return Optional.ofNullable(nexoIdentifier);
    }

    private @NotNull Material findMaterial() {
         var material = itemMaterial == null ? null : Material.getMaterial(itemMaterial);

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
                && Objects.equals(namespace(), that.namespace())
                && Objects.equals(key(), that.key())
                && Objects.equals(nexoIdentifier, that.nexoIdentifier)
                && Objects.equals(itemMaterial, that.itemMaterial)
                && Objects.equals(itemNameMiniMessage, that.itemNameMiniMessage)
                && Objects.equals(itemLoreMiniMessage, that.itemLoreMiniMessage)
                && Objects.equals(customModelDataComponentStrings, that.customModelDataComponentStrings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(namespace(), key(), nexoIdentifier, itemMaterial, itemNameMiniMessage,
                itemLoreMiniMessage, enchanted, customModelDataComponentStrings);
    }
}
