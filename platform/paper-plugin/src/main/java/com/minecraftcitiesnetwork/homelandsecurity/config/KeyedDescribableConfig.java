package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public abstract class KeyedDescribableConfig {
    protected final @NotNull String descriptionMiniMessage;

    protected final @NotNull String nameMiniMessage;

    protected final @NotNull String namespace;

    protected final @NotNull String key;

    private final @NotNull KeyedDescribable keyedDescribable;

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

    public @NotNull String descriptionMiniMessage() {
        return descriptionMiniMessage;
    }

    public @NotNull String nameMiniMessage() {
        return nameMiniMessage;
    }

    public @NotNull String namespace() {
        return namespace;
    }

    public @NotNull String key() {
        return key;
    }

    public @NotNull KeyedDescribable keyedDescribable() {
        return keyedDescribable;
    }

    // Reads the field key, not key(): this runs in the constructor, and a subclass that overrides
    // key() would be asked before its own fields were set.
    private @NotNull KeyedDescribable buildKeyedDescribable() {
        return new SimpleKeyedDescribable(new NamespacedKey(
                namespace,
                key),
                Describable.of(
                        MiniMessageUtil.parseOrPlain(nameMiniMessage),
                        MiniMessageUtil.parseOrPlain(descriptionMiniMessage)
                )
        );
    }
}
