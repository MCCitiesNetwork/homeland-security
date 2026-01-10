package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * Simple {@link KeyedDescribable} implementation binding a {@link NamespacedKey}
 * to a {@link Describable} that can provide a localized {@code Component}.
 */
public record KeyedDescribableImp(NamespacedKey namespacedKey, Describable describable) implements KeyedDescribable {

    @Override
    public @NotNull Describable describable() {
        return describable;
    }

    @Override
    public @NotNull NamespacedKey key() {
        return namespacedKey;
    }
}
