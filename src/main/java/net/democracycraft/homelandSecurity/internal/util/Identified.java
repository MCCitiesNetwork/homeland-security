package net.democracycraft.homelandSecurity.internal.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * An enum constant a screen option names by a stable text id, and the one lookup from that text
 * back to the constant.
 */
public interface Identified {

    /** The text the option is stored and sent under. */
    @NotNull String id();

    /** The constant of {@code type} whose id is exactly {@code id}, or empty for any other text, {@code null} too. */
    static <E extends Enum<E> & Identified> @NotNull Optional<E> byId(
            @NotNull Class<E> type, @Nullable String id) {
        return find(type, id, false);
    }

    /** {@link #byId}, with letter case ignored. */
    static <E extends Enum<E> & Identified> @NotNull Optional<E> byIdIgnoringCase(
            @NotNull Class<E> type, @Nullable String id) {
        return find(type, id, true);
    }

    private static <E extends Enum<E> & Identified> @NotNull Optional<E> find(
            @NotNull Class<E> type, @Nullable String id, boolean ignoreCase) {
        if (id == null) {
            return Optional.empty();
        }
        for (E constant : type.getEnumConstants()) {
            if (ignoreCase ? constant.id().equalsIgnoreCase(id) : constant.id().equals(id)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }
}
