package net.democracycraft.homelandSecurity.internal.util.database;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Splits the values of an {@code IN (...)} list into pieces small enough for one statement each.
 * One query per chunk replaces one query per row, which at boot meant thousands of them.
 */
public final class SqlChunks {

    /** Values per {@code IN (...)} list. */
    public static final int SIZE = 1_000;

    private SqlChunks() {
    }

    /**
     * @return the values in order, {@link #SIZE} at a time; empty when there are none
     */
    public static <T> @NotNull List<List<T>> of(@NotNull Collection<T> values) {
        List<T> all = List.copyOf(values);
        List<List<T>> chunks = new ArrayList<>();
        for (int start = 0; start < all.size(); start += SIZE) {
            chunks.add(all.subList(start, Math.min(start + SIZE, all.size())));
        }
        return chunks;
    }
}
