package net.democracycraft.homelandSecurity.src.util;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.NamespacedKey;

public record KeyedDescribableImp(NamespacedKey namespacedKey, Describable describable) implements KeyedDescribable {

    @Override
    public Describable describable() {
        return null;
    }

    @Override
    public NamespacedKey key() {
        return null;
    }
}
