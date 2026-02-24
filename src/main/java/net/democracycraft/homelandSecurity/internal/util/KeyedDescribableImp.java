package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * Simple {@link KeyedDescribable} implementation binding a {@link NamespacedKey}
 * to a {@link Describable} that can provide a localized {@code Component}.
 */
public class KeyedDescribableImp extends DescribableImp implements KeyedDescribable {

    private final @NotNull NamespacedKey namespacedKey;

    public KeyedDescribableImp(@NotNull NamespacedKey namespacedKey, @NotNull Describable describable) {
        super(describable.getName(), describable.getDescription());
        this.namespacedKey = namespacedKey;
    }

    @Override
    public @NotNull NamespacedKey getNamespaceKey() {
        return namespacedKey;
    }
}
