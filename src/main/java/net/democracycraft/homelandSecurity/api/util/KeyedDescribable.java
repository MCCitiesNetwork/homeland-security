package net.democracycraft.homelandSecurity.api.util;

import org.bukkit.NamespacedKey;

public interface KeyedDescribable {
    Describable describable();

    NamespacedKey key();
}
