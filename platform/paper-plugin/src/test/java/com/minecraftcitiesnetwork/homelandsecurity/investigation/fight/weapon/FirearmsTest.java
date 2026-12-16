package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon;

import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagIO.Compression;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/**
 * Telling a gun from a bow off the bytes this plugin already stores, with no WeaponMechanics on
 * the class path - which is the situation a case recorded with it is in once it is removed.
 * <p>
 * The bytes are built the way {@code ItemStack.serializeAsBytes} writes them: a gzip-compressed
 * compound with the item id, the count and a {@code components} compound.
 */
class FirearmsTest {

    @Test
    @DisplayName("a stored gun is recognised by the title tag WeaponMechanics stamps on it")
    void aStoredGunIsRecognisedByItsTitle() throws IOException {
        byte[] gun = item("minecraft:iron_hoe", "AK_47", Compression.GZIP);

        Assertions.assertThat(Firearms.weaponTitle(gun)).contains("AK_47");
        Assertions.assertThat(Firearms.isFirearm(gun)).isTrue();
    }

    @Test
    void anItemWithoutTheTagIsNotAGun() throws IOException {
        Assertions.assertThat(Firearms.isFirearm(item("minecraft:bow", null, Compression.GZIP))).isFalse();
    }

    @Test
    void aBlankTitleIsNotAGun() throws IOException {
        Assertions.assertThat(Firearms.isFirearm(item("minecraft:iron_hoe", "  ", Compression.GZIP))).isFalse();
    }

    @Test
    @DisplayName("bytes that were never an item are refused, not guessed at")
    void unreadableBytesAreNotAGun() {
        Assertions.assertThat(Firearms.isFirearm(new byte[0])).isFalse();
        Assertions.assertThat(Firearms.isFirearm("not an item".getBytes(StandardCharsets.UTF_8))).isFalse();
    }

    @Test
    void uncompressedBytesAreReadToo() throws IOException {
        Assertions.assertThat(Firearms.weaponTitle(item("minecraft:iron_hoe", "Glock", Compression.NONE))).contains("Glock");
    }

    @Test
    @DisplayName("a live item is read through its persistent data container under the same key")
    void aLiveItemIsReadThroughItsContainer() {
        ItemMeta meta = Mockito.mock(ItemMeta.class);
        PersistentDataContainer container = Mockito.mock(PersistentDataContainer.class);
        Mockito.when(meta.getPersistentDataContainer()).thenReturn(container);
        Mockito.when(container.get(Firearms.WEAPON_TITLE, PersistentDataType.STRING)).thenReturn("M4A1");

        Assertions.assertThat(Firearms.weaponTitle(meta)).contains("M4A1");
    }

    @Test
    void theKeyIsTheOneWeaponMechanicsWrites() {
        // Verified against WeaponMechanics 4.3.1: CustomTag.WEAPON_TITLE is owned by
        // 'weaponmechanics' and its id is the enum name lower-cased with hyphens.
        Assertions.assertThat(Firearms.WEAPON_TITLE.asString()).isEqualTo("weaponmechanics:weapon-title");
    }

    private static byte[] item(String id, String title, Compression compression) throws IOException {
        CompoundBinaryTag.Builder components = CompoundBinaryTag.builder();
        if (title != null) {
            components.put("minecraft:custom_data", CompoundBinaryTag.builder()
                    .putString("weaponmechanics:weapon-title", title)
                    .putInt("weaponmechanics:ammo-left", 17)
                    .build());
        }
        CompoundBinaryTag item = CompoundBinaryTag.builder()
                .putString("id", id)
                .putInt("count", 1)
                .put("components", components.build())
                .putInt("DataVersion", 4325)
                .build();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BinaryTagIO.writer().write(item, out, compression);
        return out.toByteArray();
    }
}
