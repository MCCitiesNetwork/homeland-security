package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailInventoryVault.StoredBelongings;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailInventoryVault.RestorePlan;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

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

        assertThat(plan.storage()).hasSize(STORAGE_SIZE);
        assertThat(plan.storage()[0]).isSameAs(sword);
        assertThat(plan.armor()).hasSize(ARMOR_SIZE);
        assertThat(plan.armor()[0]).isSameAs(helmet);
        assertThat(plan.offHand()).isSameAs(shield);
        assertThat(plan.overflow()).isEmpty();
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

        assertThat(plan.storage()).hasSize(STORAGE_SIZE);
        assertThat(plan.storage()[0]).isSameAs(sword);
        assertThat(plan.offHand()).isNull();
        assertThat(plan.overflow()).containsExactly(onCursor);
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

        assertThat(plan.storage()[0]).isSameAs(kept);
        assertThat(plan.overflow())
                .containsExactlyInAnyOrder(pastTheEnd, extraArmourPiece, secondOffHandStack);
    }

    @Test
    void nothingFiledIsEverLeftOutOfThePlan() {
        List<ItemStack> filed = new ArrayList<>();
        Map<Integer, ItemStack> storedBySlot = new java.util.HashMap<>();
        Map<Integer, ItemStack> wornBySlot = new java.util.HashMap<>();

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
        count(placements, new ItemStack[]{plan.offHand()});
        count(placements, plan.overflow().toArray(new ItemStack[0]));

        assertThat(placements.keySet()).containsExactlyInAnyOrderElementsOf(filed);
        assertThat(placements.values()).allMatch(placed -> placed == 1);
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
        return mock(ItemStack.class, name);
    }
}
