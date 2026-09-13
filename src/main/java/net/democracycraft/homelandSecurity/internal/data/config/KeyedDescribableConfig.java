package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public abstract class KeyedDescribableConfig {
    protected final String descriptionMiniMessage;

    protected final String nameMiniMessage;

    protected final String namespace;

    protected final String key;

    private final KeyedDescribable keyedDescribable;

    public KeyedDescribableConfig(
            @NotNull String descriptionMiniMessage,
            @NotNull String nameMiniMessage,
            @NotNull String namespace,
            @NotNull String key
    ) {
        this.descriptionMiniMessage = descriptionMiniMessage;
        this.nameMiniMessage = nameMiniMessage;
        this.namespace = namespace;
        this.key = key;
        this.keyedDescribable = buildKeyedDescribable(); // build once during construction to avoid repeated mini-message parsing every call
    }

    public @NotNull String getDescriptionMiniMessage() {
        return descriptionMiniMessage;
    }

    public @NotNull String getNameMiniMessage() {
        return nameMiniMessage;
    }

    public @NotNull String getNamespace() {
        return namespace;
    }

    public @NotNull String getKey() {
        return key;
    }

    public @NotNull KeyedDescribable getKeyedDescribable() {
        return keyedDescribable;
    }

    // Reads the fields, not the getters: this runs in the constructor, and a subclass overriding a
    // getter would be asked before its own fields were set.
    private @NotNull KeyedDescribable buildKeyedDescribable() {
        return new KeyedDescribableImp(new NamespacedKey(
                namespace,
                key),
                Describable.of(
                        MiniMessageUtil.parseOrPlain(nameMiniMessage),
                        MiniMessageUtil.parseOrPlain(descriptionMiniMessage)
                )
        );
    }
}
