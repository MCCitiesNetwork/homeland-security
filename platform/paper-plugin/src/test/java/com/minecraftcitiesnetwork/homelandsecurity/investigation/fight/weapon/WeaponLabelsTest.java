package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/** What a weapon is called on a case screen: the gun's title before the hoe it is made of. */
class WeaponLabelsTest {

    @Test
    @DisplayName("a gun is named by its title, not by the hoe it is made of")
    void aGunIsNamedByItsTitle() {
        ItemStack gun = item(Material.IRON_HOE, "AK_47", null);

        Assertions.assertThat(WeaponLabels.name(gun)).contains("AK 47");
    }

    @Test
    void aRenamedItemIsNamedAsItWasRenamed() {
        ItemStack sword = item(Material.IRON_SWORD, null, Component.text("Excalibur"));

        Assertions.assertThat(WeaponLabels.name(sword)).contains("Excalibur");
    }

    @Test
    void aPlainItemIsNamedByItsMaterialTheWayTheSuspectScreenAlwaysHas() {
        Assertions.assertThat(WeaponLabels.name(item(Material.IRON_SWORD, null, null))).contains("iron sword");
    }

    @Test
    @DisplayName("an empty hand has no name, so the caller can say 'bare hands' in its own words")
    void anEmptyHandHasNoName() {
        Assertions.assertThat(WeaponLabels.name(item(Material.AIR, null, null))).isEmpty();
    }

    @Test
    void titlesAndMaterialsAreHumanised() {
        Assertions.assertThat(WeaponLabels.humaniseTitle("Desert_Eagle")).isEqualTo("Desert Eagle");
        Assertions.assertThat(WeaponLabels.humaniseTitle(" Glock ")).isEqualTo("Glock");
        Assertions.assertThat(WeaponLabels.humaniseMaterial("DIAMOND_AXE")).isEqualTo("diamond axe");
    }

    private static ItemStack item(Material material, String title, Component displayName) {
        ItemStack item = Mockito.mock(ItemStack.class);
        Mockito.when(item.getType()).thenReturn(material);
        ItemMeta meta = Mockito.mock(ItemMeta.class);
        PersistentDataContainer container = Mockito.mock(PersistentDataContainer.class);
        Mockito.when(meta.getPersistentDataContainer()).thenReturn(container);
        Mockito.when(container.get(Firearms.WEAPON_TITLE, PersistentDataType.STRING)).thenReturn(title);
        Mockito.when(meta.hasDisplayName()).thenReturn(displayName != null);
        Mockito.when(meta.displayName()).thenReturn(displayName);
        Mockito.when(item.getItemMeta()).thenReturn(meta);
        return item;
    }
}
