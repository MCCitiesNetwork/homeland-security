package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon;

import net.kyori.adventure.nbt.BinaryTag;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagIO.Compression;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import net.kyori.adventure.nbt.StringBinaryTag;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;

/**
 * Tells a gun from everything else by the title WeaponMechanics stamps on it.
 * <p>
 * WeaponMechanics writes its weapon title into the item's persistent data container under
 * {@code weaponmechanics:weapon-title}, and that container is part of the item bytes this plugin
 * already stores with every attack. So a stored weapon can be recognised as a gun on any server,
 * including one where WeaponMechanics has since been removed, without the plugin's classes being
 * anywhere near the class path. Verified against WeaponMechanics 4.3.1; the key has been stable
 * since the tag was introduced, but check it against a newer jar before trusting an upgrade.
 * <p>
 * Two readers because callers hold the item in two shapes: a live {@link ItemStack} on a menu or
 * a scene, and raw bytes in the clue collector, which deliberately never deserialises an item.
 */
public final class Firearms {

    /** The persistent data key WeaponMechanics stores the weapon title under. */
    public static final @NotNull NamespacedKey WEAPON_TITLE = new NamespacedKey("weaponmechanics", "weapon-title");

    private static final @NotNull String COMPONENTS = "components";
    private static final @NotNull String CUSTOM_DATA = "minecraft:custom_data";

    private Firearms() {
    }

    public static boolean isFirearm(@NotNull ItemStack item) {
        return weaponTitle(item).isPresent();
    }

    public static boolean isFirearm(byte @NotNull [] itemBytes) {
        return weaponTitle(itemBytes).isPresent();
    }

    /** The configured weapon title - {@code AK_47}, {@code Glock} - when the item is a gun. */
    public static @NotNull Optional<String> weaponTitle(@NotNull ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return meta == null ? Optional.empty() : weaponTitle(meta);
    }

    public static @NotNull Optional<String> weaponTitle(@NotNull ItemMeta meta) {
        String title = meta.getPersistentDataContainer().get(WEAPON_TITLE, PersistentDataType.STRING);
        return title == null || title.isBlank() ? Optional.empty() : Optional.of(title);
    }

    /**
     * The weapon title read straight out of serialised item bytes: the {@code components} compound,
     * its {@code minecraft:custom_data} compound, the key inside. Nothing is deserialised into an
     * item, so this works without a running server and costs one pass over the NBT.
     */
    public static @NotNull Optional<String> weaponTitle(byte @NotNull [] itemBytes) {
        if (itemBytes.length == 0) return Optional.empty();
        return readItem(itemBytes).flatMap(Firearms::titleIn);
    }

    private static @NotNull Optional<String> titleIn(@NotNull CompoundBinaryTag item) {
        BinaryTag components = item.get(COMPONENTS);
        if (!(components instanceof CompoundBinaryTag componentTags)) return Optional.empty();
        BinaryTag customData = componentTags.get(CUSTOM_DATA);
        if (!(customData instanceof CompoundBinaryTag customTags)) return Optional.empty();
        BinaryTag title = customTags.get(WEAPON_TITLE.asString());
        if (!(title instanceof StringBinaryTag titleTag) || titleTag.value().isBlank()) return Optional.empty();
        return Optional.of(titleTag.value());
    }

    /**
     * Bytes as {@code ItemStack.serializeAsBytes} writes them: gzip-compressed NBT, with the
     * uncompressed form tolerated. Bytes that are neither read as no item at all; the reader
     * reports a bad tag type as an {@link IllegalArgumentException}, not an {@link IOException}.
     */
    private static @NotNull Optional<CompoundBinaryTag> readItem(byte @NotNull [] itemBytes) {
        try {
            return Optional.of(BinaryTagIO.reader().read(new ByteArrayInputStream(itemBytes), Compression.GZIP));
        } catch (IOException | RuntimeException notGzip) {
            try {
                return Optional.of(BinaryTagIO.reader().read(new ByteArrayInputStream(itemBytes), Compression.NONE));
            } catch (IOException | RuntimeException unreadable) {
                return Optional.empty();
            }
        }
    }
}
