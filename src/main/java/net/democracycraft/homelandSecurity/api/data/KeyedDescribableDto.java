package net.democracycraft.homelandSecurity.api.data;

import org.jetbrains.annotations.NotNull;

/**
 * Serializable counterpart of {@code KeyedDescribable}.
 */
public interface KeyedDescribableDto extends Dto {

    /**
     * Namespace of the key.
     */
    @NotNull String keyNamespace();

    /**
     * Value of the key.
     */
    @NotNull String keyValue();

    @NotNull DescribableDto describable();
}
