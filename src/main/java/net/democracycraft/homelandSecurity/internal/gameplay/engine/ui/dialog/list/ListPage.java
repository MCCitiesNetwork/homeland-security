package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list;

import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * One page of a list.
 *
 * @param items   the items on this page, in order
 * @param matches how many items passed the find and the filters
 * @param total   how many items the list holds
 * @param page    this page's number, from 1
 * @param pages   how many pages the matches fill; at least 1
 */
public record ListPage<T>(@NotNull List<T> items, int matches, int total, int page, int pages) {

    public ListPage {
        items = List.copyOf(items);
    }

    /**
     * One page of {@code items}, in the order given, for a list with no find and no filters.
     *
     * @param page     the page to show, from 1; a page out of range shows the nearest one
     * @param pageSize items per page; must be at least 1
     */
    public static <T> @NotNull ListPage<T> of(@NotNull Collection<T> items, int page, int pageSize) {
        return slice(List.copyOf(items), items.size(), page, pageSize);
    }

    /** One page of {@code items}, sorted by {@code order}, as {@link #of(Collection, int, int)}. */
    public static <T> @NotNull ListPage<T> of(@NotNull Collection<T> items, @NotNull Comparator<? super T> order,
                                              int page, int pageSize) {
        return slice(items.stream().sorted(order).toList(), items.size(), page, pageSize);
    }

    /** The page of {@code matches} at {@code page}, out of a list of {@code total} items. */
    static <T> @NotNull ListPage<T> slice(@NotNull List<T> matches, int total, int page, int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize must be at least 1, was " + pageSize);
        }
        int pages = Math.max(1, (matches.size() + pageSize - 1) / pageSize);
        int shown = Math.clamp(page, 1, pages);
        int from = (shown - 1) * pageSize;
        int to = Math.min(from + pageSize, matches.size());
        return new ListPage<>(matches.subList(from, to), matches.size(), total, shown, pages);
    }

    /** True when there is more than one page. */
    public boolean showsPageCount() {
        return pages > 1;
    }
}
