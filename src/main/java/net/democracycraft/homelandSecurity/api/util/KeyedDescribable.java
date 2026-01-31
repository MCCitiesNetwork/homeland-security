package net.democracycraft.homelandSecurity.api.util;

import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

public interface KeyedDescribable {
    @NotNull Describable describable();

    @NotNull NamespacedKey key();

    @Contract("_, _ -> new")
    static @NonNull KeyedDescribable of(@NotNull NamespacedKey key, @NotNull Describable describable) {
        return new KeyedDescribableImp(key, describable);
    }
}
