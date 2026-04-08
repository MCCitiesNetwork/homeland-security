package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public abstract class KeyedDescribableConfig {
    @ConfigValue(fieldName = "description-mini-message", comment = "The MiniMessage description of the object")
    protected final String descriptionMiniMessage;

    @ConfigValue(fieldName = "name-mini-message", comment = "The MiniMessage name of the object")
    protected final String nameMiniMessage;

    @ConfigValue(fieldName = "namespace", comment = "The namespace of the object")
    protected final String namespace;

    @ConfigValue(fieldName = "key", comment = "The key of the object")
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

    private @NotNull KeyedDescribable buildKeyedDescribable() {
        return new KeyedDescribableImp(new NamespacedKey(
                this.getNamespace(),
                this.getKey()),
                Describable.of(
                        MiniMessageUtil.parseOrPlain(this.getNameMiniMessage()),
                        MiniMessageUtil.parseOrPlain(this.getDescriptionMiniMessage())
                )
        );
    }
}
