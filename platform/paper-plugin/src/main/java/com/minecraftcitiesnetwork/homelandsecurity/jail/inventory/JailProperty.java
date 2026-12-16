package com.minecraftcitiesnetwork.homelandsecurity.jail.inventory;

import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * The prison's mark on an item: which jailing it came out of.
 * <p>
 * Written into the stack's own persistent data rather than onto the dropped entity, so it survives
 * everything the item can be put through — picked up, carried, stored in a chest, pushed down a
 * hopper, dropped again. That is the whole point: an item can only be kept away from the outside
 * world if the rule can still recognise it after it has changed hands.
 * <p>
 * The mark names the jailing, not the prisoner. Only whoever is serving that sentence may pick the
 * item back up, which makes an item passed to an accomplice worthless to them, and makes ore left
 * behind by a released prisoner worthless to everyone.
 */
public final class JailProperty {

    private static final @NotNull String KEY = "jail_property";

    private JailProperty() {
    }

    /**
     * Marks a stack as belonging to one jailing.
     *
     * @param item                         the stack to mark; empty stacks are ignored
     * @param jailInstanceUniqueIdentifier the jailing it came out of
     */
    public static void stamp(@NotNull ItemStack item, @NotNull UUID jailInstanceUniqueIdentifier) {
        if (item.isEmpty()) {
            return;
        }
        item.editPersistentDataContainer(container ->
                container.set(key(), PersistentDataType.STRING, jailInstanceUniqueIdentifier.toString()));
    }

    /**
     * The jailing a stack belongs to.
     *
     * @param item the stack to read
     * @return the jailing's identifier, or empty when the stack is not prison property
     */
    public static @NotNull Optional<UUID> stampOf(@NotNull ItemStack item) {
        if (item.isEmpty()) {
            return Optional.empty();
        }

        String raw = item.getPersistentDataContainer().get(key(), PersistentDataType.STRING);
        if (raw == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }

    /**
     * Whether a stack is prison property at all, whichever jailing marked it.
     */
    public static boolean isStamped(@NotNull ItemStack item) {
        return stampOf(item).isPresent();
    }

    private static @NotNull NamespacedKey key() {
        return HomelandSecurityNamespacedKey.of(KEY);
    }
}
