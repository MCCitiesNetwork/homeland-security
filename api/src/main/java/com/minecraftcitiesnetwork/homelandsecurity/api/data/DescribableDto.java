package com.minecraftcitiesnetwork.homelandsecurity.api.data;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Serializable counterpart of {@code Describable}.
 * <p>
 * We store plain strings so the DTO layer stays platform-agnostic and easy to persist.
 */
public record DescribableDto(
        @NotNull String namePlainText,
        @NotNull String descriptionPlainText
) implements Dto {

    public DescribableDto(
            @NotNull String namePlainText,
            @NotNull String descriptionPlainText
    ) {
        this.namePlainText = Objects.requireNonNull(namePlainText, "namePlainText");
        this.descriptionPlainText = Objects.requireNonNull(descriptionPlainText, "descriptionPlainText");
    }

}
