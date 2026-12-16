package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.mockito.Mockito;

import java.util.UUID;

/** Clue items as the search hands them out: the plugin's marks, and nothing else about the item. */
public final class ClueItems {

    private ClueItems() {
    }

    /** A clue item of a case that names no detective, as a clue is as it drops. */
    public static @NotNull ItemStack of(@NotNull UUID clueId, @NotNull UUID caseId) {
        return marked(clueId.toString(), caseId.toString(), null);
    }

    /** A clue item of a case, naming the detective it came out of the ground for. */
    public static @NotNull ItemStack brushedBy(@NotNull UUID clueId, @NotNull UUID caseId, @NotNull UUID detective) {
        return marked(clueId.toString(), caseId.toString(), detective.toString());
    }

    /** An item with no clue's mark. */
    public static @NotNull ItemStack plain() {
        return marked(null, null, null);
    }

    /** An item carrying these marks as written, which need not be ids; null leaves a mark off. */
    public static @NotNull ItemStack marked(@Nullable String clueId, @Nullable String caseId, @Nullable String brushedBy) {
        PersistentDataContainerView marks = Mockito.mock(PersistentDataContainerView.class);
        Mockito.when(marks.get(HomelandSecurityNamespacedKey.CLUE.key(), PersistentDataType.STRING)).thenReturn(clueId);
        Mockito.when(marks.get(HomelandSecurityNamespacedKey.INVESTIGATION.key(), PersistentDataType.STRING)).thenReturn(caseId);
        Mockito.when(marks.get(HomelandSecurityNamespacedKey.BRUSHED_BY.key(), PersistentDataType.STRING)).thenReturn(brushedBy);
        ItemStack stack = Mockito.mock(ItemStack.class);
        Mockito.when(stack.getPersistentDataContainer()).thenReturn(marks);
        return stack;
    }

    /** An item entity lying in the world, holding {@code stack}. */
    public static @NotNull Item lying(@NotNull ItemStack stack) {
        Item item = Mockito.mock(Item.class);
        Mockito.when(item.getItemStack()).thenReturn(stack);
        return item;
    }
}
