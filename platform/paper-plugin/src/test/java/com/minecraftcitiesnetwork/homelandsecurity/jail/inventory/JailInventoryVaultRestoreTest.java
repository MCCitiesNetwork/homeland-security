package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryVault.StoredBelongings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.inventory.JailInventoryVault.RestorePlan;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/**
 * The property room's restore plan: what comes back, and to which slot.
 * <p>
 * A prisoner has one set of belongings and the table's key enforces it, so this only ever plans one
 * - but it plans all of it. An item the plan leaves out is an item the prisoner never sees again,
 * which is how the incident that led to this started: two sets were written onto one player in
 * turn, and the second replaced the first.
 */
class JailInventoryVaultRestoreTest {

    private static final int STORAGE_SIZE = 36;
    private static final int ARMOR_SIZE = 4;

    @Test
    void restoresBelongingsSlotForSlot() {
        ItemStack sword = item("sword");
        ItemStack helmet = item("helmet");
        ItemStack shield = item("shield");

        RestorePlan plan = JailInventoryVault.planRestore(
                new StoredBelongings(storage(Map.of(0, sword)), armor(Map.of(0, helmet)), new ItemStack[]{shield}),
                STORAGE_SIZE,
                ARMOR_SIZE);

        Assertions.assertThat(plan.storage()).hasSize(STORAGE_SIZE);
        Assertions.assertThat(plan.storage()[0]).isSameAs(sword);
        Assertions.assertThat(plan.armor()).hasSize(ARMOR_SIZE);
        Assertions.assertThat(plan.armor()[0]).isSameAs(helmet);
        Assertions.assertThat(plan.offHand()).containsSame(shield);
        Assertions.assertThat(plan.overflow()).isEmpty();
    }

    @Test
    void theStackOnTheCursorHasNoSlotOfItsOwnAndComesBackAsOverflow() {
        ItemStack sword = item("sword");
        ItemStack onCursor = item("onCursor");

        // take() files the cursor stack past the last real slot; see JailInventoryVault#take.
        ItemStack[] withCursor = Arrays.copyOf(storage(Map.of(0, sword)), STORAGE_SIZE + 1);
        withCursor[STORAGE_SIZE] = onCursor;

        RestorePlan plan = JailInventoryVault.planRestore(
                new StoredBelongings(withCursor, armor(Map.of()), new ItemStack[0]), STORAGE_SIZE, ARMOR_SIZE);

        Assertions.assertThat(plan.storage()).hasSize(STORAGE_SIZE);
        Assertions.assertThat(plan.storage()[0]).isSameAs(sword);
        Assertions.assertThat(plan.offHand()).isEmpty();
        Assertions.assertThat(plan.overflow()).containsExactly(onCursor);
    }

    @Test
    void anOffHandHoldingNothingLeavesTheOffHandEmpty() {
        RestorePlan nullSlot = JailInventoryVault.planRestore(
                new StoredBelongings(storage(Map.of()), armor(Map.of()), new ItemStack[]{null}), STORAGE_SIZE, ARMOR_SIZE);
        RestorePlan noSlot = JailInventoryVault.planRestore(
                new StoredBelongings(storage(Map.of()), armor(Map.of()), new ItemStack[0]), STORAGE_SIZE, ARMOR_SIZE);

        Assertions.assertThat(nullSlot.offHand()).isEmpty();
        Assertions.assertThat(noSlot.offHand()).isEmpty();
        Assertions.assertThat(nullSlot.overflow()).isEmpty();
        Assertions.assertThat(noSlot.overflow()).isEmpty();
    }

    @Test
    void aRowFromBeforeTheOffHandWasKeptReadsAsNothingStored() {
        JailInventoryEntity marker = JailInventoryEntity.marker(UUID.randomUUID(), UUID.randomUUID(), "HELD");

        Assertions.assertThat(marker.storageBytesOrEmpty()).isEmpty();
        Assertions.assertThat(marker.armorBytesOrEmpty()).isEmpty();
        Assertions.assertThat(marker.offHandBytesOrEmpty()).isEmpty();
    }

    @Test
    void belongingsFiledIntoMoreSlotsThanTheInventoryHasStillComeBackInFull() {
        ItemStack kept = item("kept");
        ItemStack pastTheEnd = item("pastTheEnd");
        ItemStack extraArmourPiece = item("extraArmourPiece");
        ItemStack secondOffHandStack = item("secondOffHandStack");

        ItemStack[] oversizedStorage = Arrays.copyOf(storage(Map.of(0, kept)), STORAGE_SIZE + 4);
        oversizedStorage[STORAGE_SIZE + 3] = pastTheEnd;

        ItemStack[] oversizedArmor = Arrays.copyOf(armor(Map.of()), ARMOR_SIZE + 1);
        oversizedArmor[ARMOR_SIZE] = extraArmourPiece;

        RestorePlan plan = JailInventoryVault.planRestore(
                new StoredBelongings(oversizedStorage, oversizedArmor, new ItemStack[]{null, secondOffHandStack}),
                STORAGE_SIZE,
                ARMOR_SIZE);

        Assertions.assertThat(plan.storage()[0]).isSameAs(kept);
        Assertions.assertThat(plan.overflow())
                .containsExactlyInAnyOrder(pastTheEnd, extraArmourPiece, secondOffHandStack);
    }

    @Test
    void nothingFiledIsEverLeftOutOfThePlan() {
        List<ItemStack> filed = new ArrayList<>();
        Map<Integer, ItemStack> storedBySlot = new HashMap<>();
        Map<Integer, ItemStack> wornBySlot = new HashMap<>();

        for (int slot = 0; slot < ARMOR_SIZE; slot++) {
            ItemStack worn = item("worn" + slot);
            wornBySlot.put(slot, worn);
            filed.add(worn);
        }
        for (int slot = 0; slot < STORAGE_SIZE; slot++) {
            ItemStack stored = item("stored" + slot);
            storedBySlot.put(slot, stored);
            filed.add(stored);
        }

        ItemStack onCursor = item("onCursor");
        ItemStack held = item("held");
        filed.add(onCursor);
        filed.add(held);

        ItemStack[] full = Arrays.copyOf(storage(storedBySlot), STORAGE_SIZE + 1);
        full[STORAGE_SIZE] = onCursor;

        RestorePlan plan = JailInventoryVault.planRestore(
                new StoredBelongings(full, armor(wornBySlot), new ItemStack[]{held}), STORAGE_SIZE, ARMOR_SIZE);

        Map<ItemStack, Integer> placements = new IdentityHashMap<>();
        count(placements, plan.storage());
        count(placements, plan.armor());
        count(placements, plan.offHand().stream().toArray(ItemStack[]::new));
        count(placements, plan.overflow().toArray(new ItemStack[0]));

        Assertions.assertThat(placements.keySet()).containsExactlyInAnyOrderElementsOf(filed);
        Assertions.assertThat(placements.values()).allMatch(placed -> placed == 1);
    }

    private static void count(Map<ItemStack, Integer> placements, ItemStack[] items) {
        for (ItemStack item : items) {
            if (item != null) {
                placements.merge(item, 1, Integer::sum);
            }
        }
    }

    private static ItemStack[] storage(Map<Integer, ItemStack> bySlot) {
        return fill(new ItemStack[STORAGE_SIZE], bySlot);
    }

    private static ItemStack[] armor(Map<Integer, ItemStack> bySlot) {
        return fill(new ItemStack[ARMOR_SIZE], bySlot);
    }

    private static ItemStack[] fill(ItemStack[] slots, Map<Integer, ItemStack> bySlot) {
        bySlot.forEach((slot, item) -> slots[slot] = item);
        return slots;
    }

    /** A distinct stack per name: identity is what the assertions read, so no two may be alike. */
    private static ItemStack item(String name) {
        return Mockito.mock(ItemStack.class, name);
    }
}
