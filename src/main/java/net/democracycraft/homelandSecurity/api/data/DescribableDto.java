package net.democracycraft.homelandSecurity.api.data;

import org.jetbrains.annotations.NotNull;

/**
 * Serializable counterpart of {@code Describable}.
 * <p>
 * We store plain strings so the DTO layer stays platform-agnostic and easy to persist.
 */
public interface DescribableDto extends Dto {

    @NotNull String namePlainText();

    @NotNull String descriptionPlainText();
}

