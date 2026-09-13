package net.democracycraft.homelandSecurity.internal.util.weapon;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** What a weapon is called on a case screen: the gun's title before the hoe it is made of. */
class WeaponLabelsTest {

    @Test
    @DisplayName("a gun is named by its title, not by the hoe it is made of")
    void aGunIsNamedByItsTitle() {
        ItemStack gun = item(Material.IRON_HOE, "AK_47", null);

        assertThat(WeaponLabels.name(gun)).contains("AK 47");
    }

    @Test
    void aRenamedItemIsNamedAsItWasRenamed() {
        ItemStack sword = item(Material.IRON_SWORD, null, Component.text("Excalibur"));

        assertThat(WeaponLabels.name(sword)).contains("Excalibur");
    }

    @Test
    void aPlainItemIsNamedByItsMaterialTheWayTheSuspectScreenAlwaysHas() {
        assertThat(WeaponLabels.name(item(Material.IRON_SWORD, null, null))).contains("iron sword");
    }

    @Test
    @DisplayName("an empty hand has no name, so the caller can say 'bare hands' in its own words")
    void anEmptyHandHasNoName() {
        assertThat(WeaponLabels.name(null)).isEmpty();
        assertThat(WeaponLabels.name(item(Material.AIR, null, null))).isEmpty();
    }

    @Test
    void titlesAndMaterialsAreHumanised() {
        assertThat(WeaponLabels.humaniseTitle("Desert_Eagle")).isEqualTo("Desert Eagle");
        assertThat(WeaponLabels.humaniseTitle(" Glock ")).isEqualTo("Glock");
        assertThat(WeaponLabels.humaniseMaterial("DIAMOND_AXE")).isEqualTo("diamond axe");
    }

    private static ItemStack item(Material material, String title, Component displayName) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(material);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer container = mock(PersistentDataContainer.class);
        when(meta.getPersistentDataContainer()).thenReturn(container);
        when(container.get(Firearms.WEAPON_TITLE, PersistentDataType.STRING)).thenReturn(title);
        when(meta.hasDisplayName()).thenReturn(displayName != null);
        when(meta.displayName()).thenReturn(displayName);
        when(item.getItemMeta()).thenReturn(meta);
        return item;
    }
}
