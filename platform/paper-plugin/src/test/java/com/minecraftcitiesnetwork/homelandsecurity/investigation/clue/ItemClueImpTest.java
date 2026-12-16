package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

/**
 * The marks {@link ClueItemMarks} reads are the marks a clue's item is made with. If the clue stopped
 * writing one, no item would be read as a clue, and no take-back or carried-clue check would see it.
 */
class ItemClueImpTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");

    @Test
    @DisplayName("A clue's item carries its clue's id and its case's id")
    void theItemCarriesTheMarksThatAreRead() {
        PersistentDataContainer marks = Mockito.mock(PersistentDataContainer.class);
        ItemMeta meta = Mockito.mock(ItemMeta.class);
        Mockito.when(meta.getPersistentDataContainer()).thenReturn(marks);
        ItemStack stack = Mockito.mock(ItemStack.class);
        Mockito.when(stack.clone()).thenReturn(stack);
        Mockito.when(stack.getItemMeta()).thenReturn(meta);

        ItemClueImp clue = new ItemClueImp(Players.ALICE, Component.text("Tooth"), Component.text("A tooth"), stack,
                Mockito.mock(Location.class), CASE, AttackType.MELEE);

        Mockito.verify(marks).set(HomelandSecurityNamespacedKey.CLUE.key(), PersistentDataType.STRING,
                clue.uniqueIdentifier().toString());
        Mockito.verify(marks).set(HomelandSecurityNamespacedKey.INVESTIGATION.key(), PersistentDataType.STRING, CASE.toString());
    }
}
