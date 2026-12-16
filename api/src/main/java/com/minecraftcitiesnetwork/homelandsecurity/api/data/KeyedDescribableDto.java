package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Serializable counterpart of {@code KeyedDescribable}.
 *
 * @param keyNamespace namespace of the key
 * @param keyValue value of the key
 * @param describable the name and description the key stands for
 */
public record KeyedDescribableDto(@NotNull String keyNamespace, @NotNull String keyValue, @NotNull DescribableDto describable)
        implements Dto {

    public KeyedDescribableDto(
            @NotNull String keyNamespace,
            @NotNull String keyValue,
            @NotNull DescribableDto describable
    ) {
        this.keyNamespace = Objects.requireNonNull(keyNamespace, "keyNamespace");
        this.keyValue = Objects.requireNonNull(keyValue, "keyValue");
        this.describable = Objects.requireNonNull(describable, "describable");
    }

}
