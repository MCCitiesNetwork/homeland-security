package net.democracycraft.homelandSecurity.internal.util.weapon;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An item as the bytes an attack stores it as - the one conversion every recorder uses, so a
 * weapon reads back the same whichever listener wrote it.
 * <p>
 * Empty for no item, for air, and for an item that cannot be serialised: what the attack mapper,
 * {@link Firearms} and the menus already read as nothing in hand.
 */
public final class ItemBytes {

    private ItemBytes() {
    }

    public static byte @NotNull [] of(@Nullable ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return none();
        }
        try {
            return stack.serializeAsBytes();
        } catch (RuntimeException unserialisable) {
            return none();
        }
    }

    /** No item. A bullet is not one, which is why a gun hit stores this as its projectile. */
    public static byte @NotNull [] none() {
        return new byte[0];
    }
}
