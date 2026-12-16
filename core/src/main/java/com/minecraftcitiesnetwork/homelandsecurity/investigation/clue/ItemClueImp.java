package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.DescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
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

    private final @NotNull ItemStack item;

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
                new SimpleKeyedDescribable(
                        HomelandSecurityNamespacedKey.CLUE.key(),
                        new SimpleDescribable(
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
                new SimpleKeyedDescribable(
                        HomelandSecurityNamespacedKey.CLUE.key(),
                        new SimpleDescribable(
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

        dataContainer.set(HomelandSecurityNamespacedKey.CLUE.key() , PersistentDataType.STRING, uniqueIdentifier.toString());
        dataContainer.set(HomelandSecurityNamespacedKey.INVESTIGATION.key(),  PersistentDataType.STRING, investigationUniqueIdentifier.toString());

        item.setItemMeta(itemMeta);
    }

    @NotNull
    private static AttackType extractAttackTypeFromItem(@NotNull ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String attackTypeStr = meta.getPersistentDataContainer().get(
                    HomelandSecurityNamespacedKey.ATTACK_TYPE.key(),
                    PersistentDataType.STRING
            );
            if (attackTypeStr != null) {
                return AttackType.valueOfIgnoreCase(attackTypeStr).orElse(AttackType.MELEE);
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
        dataContainer.set(HomelandSecurityNamespacedKey.ATTACK_TYPE.key(), PersistentDataType.STRING, attackType.name());
        dataContainer.set(HomelandSecurityNamespacedKey.CLUE_UNIQUE_IDENTIFIER.key(), PersistentDataType.STRING, uniqueIdentifier.toString());
        item.setItemMeta(itemMeta);
    }


    @Override
    public @NotNull ItemStack item() {
        return item.clone();
    }


    @Override
    public @NotNull ItemClueDto toDto() {
        final KeyedDescribable describable = keyedDescribable();
        final DescribableDto describableDto = new DescribableDto(
                PlainTextComponentSerializer.plainText().serialize(describable.name()),
                PlainTextComponentSerializer.plainText().serialize(describable.description())
        );
        final KeyedDescribableDto keyedDescribableDto = new KeyedDescribableDto(
                describable.namespaceKey().getNamespace(),
                describable.namespaceKey().getKey(),
                describableDto
        );

        return new ItemClueDtoImp(
                uniqueIdentifier(),
                clueOwnerUniqueIdentifier(),
                keyedDescribableDto,
                LocationDto.of(location()),
                item.serializeAsBytes(),
                investigationUniqueIdentifier
        );
    }
}
