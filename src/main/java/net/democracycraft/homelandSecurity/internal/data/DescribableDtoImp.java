package net.democracycraft.homelandSecurity.internal.data;

import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Immutable DTO implementation for describables.
 */
public record DescribableDtoImp(
        String namePlainText,
        String descriptionPlainText
) implements DescribableDto {

    public DescribableDtoImp(
            @NotNull String namePlainText,
            @NotNull String descriptionPlainText
    ) {
        this.namePlainText = Objects.requireNonNull(namePlainText, "namePlainText");
        this.descriptionPlainText = Objects.requireNonNull(descriptionPlainText, "descriptionPlainText");
    }

    @Override
    public @NotNull String namePlainText() {
        return namePlainText;
    }

    @Override
    public @NotNull String descriptionPlainText() {
        return descriptionPlainText;
    }
}

