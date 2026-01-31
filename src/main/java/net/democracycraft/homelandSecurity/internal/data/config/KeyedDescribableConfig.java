package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import org.jetbrains.annotations.NotNull;

public abstract class KeyedDescribableConfig {
    @ConfigValue(fieldName = "description-mini-message")
    protected final String descriptionMiniMessage;

    @ConfigValue(fieldName = "name-mini-message")
    protected final String nameMiniMessage;

    @ConfigValue(fieldName = "namespace")
    protected final String namespace;

    @ConfigValue(fieldName = "key")
    protected final String key;

    public KeyedDescribableConfig(@NotNull String descriptionMiniMessage, @NotNull String nameMiniMessage, @NotNull String namespace, @NotNull String key) {
        this.descriptionMiniMessage = descriptionMiniMessage;
        this.nameMiniMessage = nameMiniMessage;
        this.namespace = namespace;
        this.key = key;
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
}
