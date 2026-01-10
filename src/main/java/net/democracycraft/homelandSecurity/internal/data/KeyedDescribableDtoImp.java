package net.democracycraft.homelandSecurity.internal.data;

import net.democracycraft.homelandSecurity.api.data.DescribableDto;
import net.democracycraft.homelandSecurity.api.data.KeyedDescribableDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Immutable DTO implementation for keyed describables.
 */
public record KeyedDescribableDtoImp(String keyNamespace, String keyValue, DescribableDto describable)
        implements KeyedDescribableDto {

    public KeyedDescribableDtoImp(@NotNull String keyNamespace,
                                  @NotNull String keyValue,
                                  @NotNull DescribableDto describable) {
        this.keyNamespace = Objects.requireNonNull(keyNamespace, "keyNamespace");
        this.keyValue = Objects.requireNonNull(keyValue, "keyValue");
        this.describable = Objects.requireNonNull(describable, "describable");
    }

    @Override
    public @NotNull String keyNamespace() {
        return keyNamespace;
    }

    @Override
    public @NotNull String keyValue() {
        return keyValue;
    }

    @Override
    public @NotNull DescribableDto describable() {
        return describable;
    }
}
