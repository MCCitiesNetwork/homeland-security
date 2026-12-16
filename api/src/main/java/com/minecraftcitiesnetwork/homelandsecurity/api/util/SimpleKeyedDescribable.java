package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/**
 * Simple {@link KeyedDescribable} implementation binding a {@link NamespacedKey}
 * to a {@link Describable} that can provide a localized {@code Component}.
 */
public class SimpleKeyedDescribable extends SimpleDescribable implements KeyedDescribable {

    private final @NotNull NamespacedKey namespacedKey;

    public SimpleKeyedDescribable(@NotNull NamespacedKey namespacedKey, @NotNull Describable describable) {
        super(describable.name(), describable.description());
        this.namespacedKey = namespacedKey;
    }

    @Override
    public @NotNull NamespacedKey namespaceKey() {
        return namespacedKey;
    }
}
