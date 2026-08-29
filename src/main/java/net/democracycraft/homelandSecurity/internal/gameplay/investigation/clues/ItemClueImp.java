package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.item.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * {@link ItemClue} implementation backed by an {@link ItemStack}.
 * <p>
 * This class can be constructed from either an {@link ItemStack} or its serialized bytes using
 * {@link ItemStack#deserializeBytes(byte[])}.
 */
public final class ItemClueImp extends OwnedClueImp<ItemClueDto> implements ItemClue {

    private final ItemStack item;

    public ItemClueImp(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Component name,
            @NotNull Component description,
            @NotNull ItemStack item,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull AttackType attackType
    ) {
        super(
                UUID.randomUUID(),
                Objects.requireNonNull(clueOwnerUniqueIdentifier, "clueOwnerUniqueIdentifier"),
                new KeyedDescribableImp(
                        HomelandSecurityNamespacedKey.CLUE.getKey(),
                        new DescribableImp(
                                Objects.requireNonNull(name, "name"),
                                Objects.requireNonNull(description, "description")
                        )
                ),
                Objects.requireNonNull(location, "location"),
                investigationUniqueIdentifier
        );
        this.item = Objects.requireNonNull(item, "item").clone();
        addInvestigationInfoToItem();
        addPersistenceToItem(attackType);
    }

    public ItemClueImp(
            @NotNull UUID clueIdentifier,
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Component name,
            @NotNull Component description,
            @NotNull ItemStack item,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull AttackType attackType
    ) {
        super(
                Objects.requireNonNull(clueIdentifier, "clueIdentifier"),
                Objects.requireNonNull(clueOwnerUniqueIdentifier, "clueOwnerUniqueIdentifier"),
                new KeyedDescribableImp(
                        HomelandSecurityNamespacedKey.CLUE.getKey(),
                        new DescribableImp(
                                Objects.requireNonNull(name, "name"),
                                Objects.requireNonNull(description, "description")
                        )
                ),
                Objects.requireNonNull(location, "location"),
                investigationUniqueIdentifier
        );
        this.item = Objects.requireNonNull(item, "item").clone();
        addInvestigationInfoToItem();
        addPersistenceToItem(attackType);
    }


    public ItemClueImp(
            @NotNull UUID clueIdentifier,
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Component name,
            @NotNull Component description,
            byte @NotNull [] itemBytes,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
    ) {

        this(
                clueIdentifier,
                clueOwnerUniqueIdentifier,
                name,
                description,
                ItemStack.deserializeBytes(Objects.requireNonNull(itemBytes, "itemBytes")),
                location,
                investigationUniqueIdentifier,
                extractAttackTypeFromItem(ItemStack.deserializeBytes(Objects.requireNonNull(itemBytes, "itemBytes")))
        );
    }

    public ItemClueImp(
            @NotNull UUID clueOwnerUniqueIdentifier,
            @NotNull Component name,
            @NotNull Component description,
            byte @NotNull [] itemBytes,
            @NotNull Location location,
            @NotNull UUID investigationUniqueIdentifier
    ) {

        this(
                clueOwnerUniqueIdentifier,
                name,
                description,
                ItemStack.deserializeBytes(Objects.requireNonNull(itemBytes, "itemBytes")),
                location,
                investigationUniqueIdentifier,
                extractAttackTypeFromItem(ItemStack.deserializeBytes(Objects.requireNonNull(itemBytes, "itemBytes")))
        );
    }

    public void addInvestigationInfoToItem() {

        ItemMeta itemMeta = item.getItemMeta();
        if (itemMeta == null) {
            itemMeta = Bukkit.getItemFactory().getItemMeta(item.getType());
            item.setItemMeta(itemMeta);
        }

        PersistentDataContainer dataContainer = itemMeta.getPersistentDataContainer();

        dataContainer.set(HomelandSecurityNamespacedKey.CLUE.getKey() , PersistentDataType.STRING, uniqueIdentifier.toString());
        dataContainer.set(HomelandSecurityNamespacedKey.INVESTIGATION.getKey(),  PersistentDataType.STRING, investigationUniqueIdentifier.toString());

        item.setItemMeta(itemMeta);
    }

    @NotNull
    private static AttackType extractAttackTypeFromItem(@NotNull ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String attackTypeStr = meta.getPersistentDataContainer().get(
                    HomelandSecurityNamespacedKey.ATTACK_TYPE.getKey(),
                    PersistentDataType.STRING
            );
            if (attackTypeStr != null) {
                AttackType retrieved = AttackType.valueOfIgnoreCase(attackTypeStr);
                if (retrieved != null) {
                    return retrieved;
                }
            }
        }
        return AttackType.MELEE; // default fallback
    }

    private void addPersistenceToItem(@NotNull AttackType attackType) {
        ItemMeta itemMeta = item.getItemMeta();
        if (itemMeta == null) {
            itemMeta = Bukkit.getItemFactory().getItemMeta(item.getType());
            item.setItemMeta(itemMeta);
        }

        PersistentDataContainer dataContainer = itemMeta.getPersistentDataContainer();
        dataContainer.set(HomelandSecurityNamespacedKey.ATTACK_TYPE.getKey(), PersistentDataType.STRING, attackType.name());
        dataContainer.set(HomelandSecurityNamespacedKey.CLUE_UNIQUE_IDENTIFIER.getKey(), PersistentDataType.STRING, uniqueIdentifier.toString());
        item.setItemMeta(itemMeta);
    }


    @Override
    public @NotNull ItemStack getItem() {
        return item.clone();
    }


    @Override
    public @NotNull ItemClueDto toDto() {
        final KeyedDescribable describable = getKeyedDescribable();
        final DescribableDto describableDto = new DescribableDtoImp(
                PlainTextComponentSerializer.plainText().serialize(describable.getName()),
                PlainTextComponentSerializer.plainText().serialize(describable.getDescription())
        );
        final KeyedDescribableDto keyedDescribableDto = new KeyedDescribableDtoImp(
                describable.getNamespaceKey().getNamespace(),
                describable.getNamespaceKey().getKey(),
                describableDto
        );

        return new ItemClueDtoImp(
                getUniqueIdentifier(),
                getClueOwnerUniqueIdentifier(),
                keyedDescribableDto,
                LocationDto.of(getLocation()),
                item.serializeAsBytes(),
                investigationUniqueIdentifier
        );
    }
}
