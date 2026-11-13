package net.democracycraft.homelandSecurity.internal.util.database;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Picks one row per case out of a table read for every case at once, for a table a case has one
 * row in. Should a case somehow have two, the first in the query's order is the one kept.
 */
public final class FirstPerCase {

    private FirstPerCase() {
    }

    /**
     * @return the first row of each case, keyed by case, in the order the cases first appear
     */
    public static <T> @NotNull Map<UUID, T> of(@NotNull Collection<T> rows, @NotNull Function<T, UUID> caseOf) {
        Map<UUID, T> first = new LinkedHashMap<>();
        for (T row : rows) {
            first.putIfAbsent(caseOf.apply(row), row);
        }
        return first;
    }
}
