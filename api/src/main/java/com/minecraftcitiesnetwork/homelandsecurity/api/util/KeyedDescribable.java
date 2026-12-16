package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface KeyedDescribable extends Describable {
    @NotNull NamespacedKey namespaceKey();

    @Contract("_, _ -> new")
    static @NotNull KeyedDescribable of(@NotNull NamespacedKey key, @NotNull Describable describable) {
        return new SimpleKeyedDescribable(key, describable);
    }
}
