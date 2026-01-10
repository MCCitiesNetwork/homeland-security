package net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues;

import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.util.DescribableImp;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    public ItemClueImp(@NotNull UUID clueOwnerUniqueIdentifier,
                       @NotNull Component name,
                       @NotNull Component description,
                       @NotNull ItemStack item,
                       @NotNull Location location,
                       @NotNull UUID investigationUniqueIdentifier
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

    public ItemClueImp(@NotNull UUID clueOwnerUniqueIdentifier,
                       @NotNull Component name,
                       @NotNull Component description,
                       byte @NotNull [] itemBytes,
                       @NotNull Location location,
                       @NotNull UUID investigationUniqueIdentifier
    ) {
        this(clueOwnerUniqueIdentifier, name, description,
                ItemStack.deserializeBytes(Objects.requireNonNull(itemBytes, "itemBytes")),
                location,investigationUniqueIdentifier);
    }

    @Override
    public @NotNull ItemStack getItem() {
        return item.clone();
    }

    @Contract(pure = true)
    @Override
    public @NotNull ItemDisplay getItemDisplay(@NotNull Location location) {
        World world = location.getWorld();

        ItemDisplay itemDisplay = world.spawn(location, ItemDisplay.class);

        itemDisplay.setItemStack(getItem());

        itemDisplay.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);

        itemDisplay.getTransformation().getScale().add(1,1,1);

        return itemDisplay;
    }

    @Override
    public @NotNull ItemClueDto toDto() {
        final KeyedDescribable describable = getKeyedDescribable();
        final DescribableDto describableDto = new DescribableDtoImp(
                PlainTextComponentSerializer.plainText().serialize(describable.describable().name()),
                PlainTextComponentSerializer.plainText().serialize(describable.describable().description())
        );
        final KeyedDescribableDto keyedDescribableDto = new KeyedDescribableDtoImp(
                describable.key().getNamespace(),
                describable.key().getKey(),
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
