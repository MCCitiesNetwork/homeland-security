package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;


/**
 * When taking a detective off a case sends it back to reported: only when an open case is left with
 * nobody on it.
 */
class CaseAdministrationTest {

    @Test
    @DisplayName("an open case left with no detective goes back to reported")
    void openAndEmptyIsReleased() {
        Assertions.assertThat(CaseAdministration.releasesWhenEmptied(0, InvestigationStatus.OPEN)).isTrue();
    }

    @Test
    @DisplayName("an open case with a detective left stays open")
    void openWithADetectiveLeftStays() {
        Assertions.assertThat(CaseAdministration.releasesWhenEmptied(1, InvestigationStatus.OPEN)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = "OPEN", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a case in any other status is not released, even with nobody on it")
    void otherStatusesStay(InvestigationStatus status) {
        Assertions.assertThat(CaseAdministration.releasesWhenEmptied(0, status)).isFalse();
    }

    @Test
    @DisplayName("a clue copy handed to staff names the staff member, so its loss is never a detective's")
    void givenCopiesNameWhoGotThem() {
        ItemStack original = Mockito.mock(ItemStack.class);
        ItemStack copy = Mockito.mock(ItemStack.class);
        Mockito.when(original.clone()).thenReturn(copy);
        Mockito.when(copy.clone()).thenReturn(copy);
        ItemClue clue = Mockito.mock(ItemClue.class);
        Mockito.when(clue.item()).thenReturn(original);
        ClueManager clues = Mockito.mock(ClueManager.class);
        Mockito.when(clues.getCluesByType(ItemClue.class)).thenReturn(List.of(clue));
        MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
        Mockito.when(investigation.clueManager()).thenReturn(clues);
        Player admin = Mockito.mock(Player.class);
        Mockito.when(admin.getUniqueId()).thenReturn(Players.CARL);
        Mockito.when(admin.getInventory()).thenReturn(Mockito.mock(PlayerInventory.class));
        Mockito.when(admin.getInventory().addItem(copy)).thenReturn(new HashMap<>());

        int given = CaseAdministration.giveItemClues(investigation, admin);

        Assertions.assertThat(given).isEqualTo(1);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<PersistentDataContainer>> edit = ArgumentCaptor.forClass(Consumer.class);
        Mockito.verify(copy).editPersistentDataContainer(edit.capture());
        PersistentDataContainer marks = Mockito.mock(PersistentDataContainer.class);
        edit.getValue().accept(marks);
        Mockito.verify(marks).set(HomelandSecurityNamespacedKey.BRUSHED_BY.key(), PersistentDataType.STRING, Players.CARL.toString());
    }
}
