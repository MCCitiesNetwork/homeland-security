package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private static final String KEY = "jail_property";

    private JailProperty() {
    }

    /**
     * Marks a stack as belonging to one jailing.
     *
     * @param plugin                       the plugin, for the key namespace
     * @param item                         the stack to mark; empty stacks are ignored
     * @param jailInstanceUniqueIdentifier the jailing it came out of
     */
    public static void stamp(@NotNull HomelandSecurity plugin, @Nullable ItemStack item, @NotNull UUID jailInstanceUniqueIdentifier) {
        if (item == null || item.isEmpty()) {
            return;
        }
        item.editPersistentDataContainer(container ->
                container.set(key(plugin), PersistentDataType.STRING, jailInstanceUniqueIdentifier.toString()));
    }

    /**
     * The jailing a stack belongs to.
     *
     * @param plugin the plugin, for the key namespace
     * @param item   the stack to read
     * @return the jailing's identifier, or null when the stack is not prison property
     */
    public static @Nullable UUID stampOf(@NotNull HomelandSecurity plugin, @Nullable ItemStack item) {
        if (item == null || item.isEmpty()) {
            return null;
        }

        String raw = item.getPersistentDataContainer().get(key(plugin), PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }

        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }

    /**
     * Whether a stack is prison property at all, whichever jailing marked it.
     */
    public static boolean isStamped(@NotNull HomelandSecurity plugin, @Nullable ItemStack item) {
        return stampOf(plugin, item) != null;
    }

    private static @NotNull NamespacedKey key(@NotNull HomelandSecurity plugin) {
        return new NamespacedKey(plugin, KEY);
    }
}
