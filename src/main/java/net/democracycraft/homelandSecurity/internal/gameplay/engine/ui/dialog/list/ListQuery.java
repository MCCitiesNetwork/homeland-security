package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What a player asked a list to show: the text to find, the chosen filters, the order and the page.
 *
 * @param find    text to find, ignoring case; blank finds everything
 * @param filters filters an item must all pass, each true for an item it keeps
 * @param order   the order of the items; {@link #keepOrder()} leaves them as given, unsorted
 * @param page    the page to show, from 1; a page out of range shows the nearest one
 */
public record ListQuery<T>(@NotNull String find, @NotNull List<Predicate<T>> filters,
                           @NotNull Comparator<? super T> order, int page) {

    /** The most digits a go-to-page box takes, so every page it accepts fits in an {@code int}. */
    public static final int PAGE_DIGITS = TypedAmounts.MAX_WHOLE_NUMBER_DIGITS;

    private static final Comparator<Object> KEEP_ORDER = (a, b) -> 0;

    public ListQuery {
        filters = List.copyOf(filters);
    }

    /** The order that keeps the items as they were given. A query in this order sorts nothing. */
    @SuppressWarnings("unchecked")
    public static <T> @NotNull Comparator<T> keepOrder() {
        return (Comparator<T>) KEEP_ORDER;
    }

    /**
     * Whether {@code text} holds what was typed into a find box, ignoring case and the spaces around
     * it. Blank finds everything. Every find in a list matches this way.
     */
    public static boolean matches(@NotNull String find, @NotNull String text) {
        return holds(needle(find), text);
    }

    /**
     * Filters, finds, orders and pages {@code all}. The filters run first, so the search text is
     * worked out only for an item every filter keeps, and only once; with a blank find it is never
     * worked out.
     *
     * @param searchable the text of an item that {@code find} is matched against
     * @param pageSize   items per page; must be at least 1
     */
    public @NotNull ListPage<T> apply(@NotNull Collection<T> all, @NotNull Function<? super T, String> searchable,
                                      int pageSize) {
        String needle = needle(find);
        Stream<T> matches = all.stream()
                .filter(this::kept)
                .filter(item -> needle.isEmpty() || holds(needle, searchable.apply(item)));
        if (order != KEEP_ORDER) {
            matches = matches.sorted(order);
        }
        return ListPage.slice(matches.toList(), all.size(), page, pageSize);
    }

    /** The items every filter keeps, in the order given, whatever the find box holds. */
    public @NotNull List<T> kept(@NotNull Collection<T> all) {
        return all.stream().filter(this::kept).toList();
    }

    private boolean kept(T item) {
        return filters.stream().allMatch(filter -> filter.test(item));
    }

    /**
     * Reads a page number typed into the go-to-page box.
     *
     * @return the page, or empty if the text is not a number from 1 to {@code pages}
     */
    public static @NotNull Optional<Integer> parsePage(@NotNull String typed, int pages) {
        if (!(TypedAmounts.wholeNumber(typed) instanceof Parsed.Ok<Integer>(Integer number))) {
            return Optional.empty();
        }
        return number >= 1 && number <= pages ? Optional.of(number) : Optional.empty();
    }

    private static @NotNull String needle(@NotNull String find) {
        return find.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean holds(@NotNull String needle, @NotNull String text) {
        return needle.isEmpty() || text.toLowerCase(Locale.ROOT).contains(needle);
    }
}
