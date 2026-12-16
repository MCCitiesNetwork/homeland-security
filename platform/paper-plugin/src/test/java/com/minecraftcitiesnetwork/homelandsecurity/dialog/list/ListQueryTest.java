package com.minecraftcitiesnetwork.homelandsecurity.dialog.list;

import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/**
 * Finds, filters, orders and pages 20 rows, each with its own name and points.
 */
class ListQueryTest {

    private record Row(String name, int points) {}

    private static final List<String> NAMES = List.of(
            "Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper",
            "Kauri", "Larch", "Maple", "Nutmeg", "Oak", "Pine", "Quince", "Rowan", "Spruce", "Teak");

    private static final Comparator<Row> BY_NAME = Comparator.comparing(Row::name);

    private static final Predicate<Row> OVER_FIFTY_POINTS = row -> row.points() > 50;

    private static final Predicate<Row> SHORT_NAME = row -> row.name().length() <= 4;

    /** Rows in a shuffled order, so the query has to sort them. Points run 3, 10, 17 and on to 136. */
    private static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < NAMES.size(); i++) {
            rows.add(new Row(NAMES.get(i), i * 7 + 3));
        }
        List<Row> shuffled = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            shuffled.add(rows.get((i * 7) % rows.size()));
        }
        return shuffled;
    }

    private static List<String> names(ListPage<Row> page) {
        return page.items().stream().map(Row::name).toList();
    }

    @Test
    void findNarrowsTheMatchesIgnoringCase() {
        ListPage<Row> page = new ListQuery<>("AR", List.of(), BY_NAME, 1).apply(rows(), Row::name, 7);

        Assertions.assertThat(names(page)).containsExactly("Cedar", "Larch");
        Assertions.assertThat(page.matches()).isEqualTo(2);
        Assertions.assertThat(page.total()).isEqualTo(20);
    }

    @Test
    void aBlankFindMatchesEverything() {
        ListPage<Row> page = new ListQuery<>("  ", List.of(), BY_NAME, 1).apply(rows(), Row::name, 20);

        Assertions.assertThat(page.matches()).isEqualTo(20);
    }

    @Test
    void twoFiltersMustBothPass() {
        ListPage<Row> page = new ListQuery<>("", List.of(OVER_FIFTY_POINTS, SHORT_NAME), BY_NAME, 1)
                .apply(rows(), Row::name, 7);

        Assertions.assertThat(names(page)).containsExactly("Ivy", "Oak", "Pine", "Teak");
        Assertions.assertThat(page.matches()).isEqualTo(4);
        Assertions.assertThat(page.total()).isEqualTo(20);
    }

    @Test
    void theOrderHolds() {
        Comparator<Row> mostPointsFirst = Comparator.comparingInt(Row::points).reversed();
        ListPage<Row> page = new ListQuery<>("", List.of(), mostPointsFirst, 1).apply(rows(), Row::name, 5);

        Assertions.assertThat(names(page)).containsExactly("Teak", "Spruce", "Rowan", "Quince", "Pine");
    }

    @Test
    void pageTwoOfSevenHoldsItemsEightToFourteen() {
        ListPage<Row> page = new ListQuery<>("", List.of(), BY_NAME, 2).apply(rows(), Row::name, 7);

        Assertions.assertThat(names(page))
                .containsExactly("Hazel", "Ivy", "Juniper", "Kauri", "Larch", "Maple", "Nutmeg");
        Assertions.assertThat(page.page()).isEqualTo(2);
        Assertions.assertThat(page.pages()).isEqualTo(3);
    }

    @Test
    void aPagePastTheEndShowsTheLastPage() {
        ListPage<Row> page = new ListQuery<>("", List.of(), BY_NAME, 9).apply(rows(), Row::name, 7);

        Assertions.assertThat(page.page()).isEqualTo(3);
        Assertions.assertThat(names(page)).containsExactly("Oak", "Pine", "Quince", "Rowan", "Spruce", "Teak");
    }

    @Test
    void aPageBeforeTheFirstShowsTheFirstPage() {
        ListPage<Row> page = new ListQuery<>("", List.of(), BY_NAME, 0).apply(rows(), Row::name, 7);

        Assertions.assertThat(page.page()).isEqualTo(1);
        Assertions.assertThat(names(page)).startsWith("Alder");
    }

    @Test
    void noMatchesIsOneEmptyPage() {
        ListPage<Row> page = new ListQuery<>("zzz", List.of(), BY_NAME, 3).apply(rows(), Row::name, 7);

        Assertions.assertThat(page.items()).isEmpty();
        Assertions.assertThat(page.matches()).isZero();
        Assertions.assertThat(page.page()).isEqualTo(1);
        Assertions.assertThat(page.pages()).isEqualTo(1);
    }

    @Test
    void parsePageReadsOnlyAPageThatExists() {
        Assertions.assertThat(ListQuery.parsePage("abc", 5)).isEmpty();
        Assertions.assertThat(ListQuery.parsePage("0", 5)).isEmpty();
        Assertions.assertThat(ListQuery.parsePage("6", 5)).isEmpty();
        Assertions.assertThat(ListQuery.parsePage("", 5)).isEmpty();
        Assertions.assertThat(ListQuery.parsePage("-2", 5)).isEmpty();
        Assertions.assertThat(ListQuery.parsePage(" 3 ", 5)).isEqualTo(Optional.of(3));
    }

    @Test
    void thePageCountShowsOnlyWithMoreThanOnePage() {
        ListPage<Row> one = new ListQuery<>("", List.of(), BY_NAME, 1).apply(rows(), Row::name, 20);
        ListPage<Row> three = new ListQuery<>("", List.of(), BY_NAME, 1).apply(rows(), Row::name, 7);

        Assertions.assertThat(one.pages()).isEqualTo(1);
        Assertions.assertThat(one.showsPageCount()).isFalse();
        Assertions.assertThat(three.showsPageCount()).isTrue();
    }

    @Test
    void theFiltersRunBeforeTheFindSoOnlyKeptItemsAreSearchedAndEachOnce() {
        AtomicInteger searched = new AtomicInteger();
        ListPage<Row> page = new ListQuery<>("a", List.of(OVER_FIFTY_POINTS, SHORT_NAME), BY_NAME, 1)
                .apply(rows(), row -> {
                    searched.incrementAndGet();
                    return row.name();
                }, 7);

        Assertions.assertThat(names(page)).containsExactly("Oak", "Teak");
        Assertions.assertThat(searched).as("Ivy, Oak, Pine and Teak pass both filters").hasValue(4);
    }

    @Test
    void aBlankFindNeverWorksOutTheSearchText() {
        AtomicInteger searched = new AtomicInteger();
        new ListQuery<>(" ", List.<Predicate<Row>>of(), BY_NAME, 1).apply(rows(), row -> {
            searched.incrementAndGet();
            return row.name();
        }, 7);

        Assertions.assertThat(searched).hasValue(0);
    }

    @Test
    void keepOrderLeavesTheItemsAsGiven() {
        List<Row> given = rows();
        ListPage<Row> page = new ListQuery<>("", List.of(), ListQuery.<Row>keepOrder(), 1).apply(given, Row::name, 3);

        Assertions.assertThat(page.items()).containsExactlyElementsOf(given.subList(0, 3));
    }

    @Test
    void keepOrderNeverCompares() {
        AtomicInteger compared = new AtomicInteger();
        Comparator<Row> counting = (a, b) -> {
            compared.incrementAndGet();
            return 0;
        };

        new ListQuery<>("", List.of(), ListQuery.<Row>keepOrder(), 1).apply(rows(), Row::name, 3);
        Assertions.assertThat(compared).hasValue(0);
        new ListQuery<>("", List.of(), counting, 1).apply(rows(), Row::name, 3);
        Assertions.assertThat(compared.get()).isPositive();
    }

    @Test
    void matchesIsTheFindRuleOnItsOwn() {
        Assertions.assertThat(ListQuery.matches("  ar ", "Cedar")).isTrue();
        Assertions.assertThat(ListQuery.matches("AR", "larch")).isTrue();
        Assertions.assertThat(ListQuery.matches("", "anything")).isTrue();
        Assertions.assertThat(ListQuery.matches("oak", "Pine")).isFalse();
    }

    @Test
    void listPageOfPagesWithoutFindingOrFiltering() {
        List<Row> given = rows();
        ListPage<Row> second = ListPage.of(given, 2, 7);

        Assertions.assertThat(second.items()).containsExactlyElementsOf(given.subList(7, 14));
        Assertions.assertThat(second.matches()).isEqualTo(20);
        Assertions.assertThat(second.total()).isEqualTo(20);
        Assertions.assertThat(second.pages()).isEqualTo(3);
        Assertions.assertThat(ListPage.of(List.<Row>of(), 4, 7).page()).isEqualTo(1);
    }

    @Test
    void listPageOfSortsWhenGivenAnOrder() {
        ListPage<Row> first = ListPage.of(rows(), BY_NAME, 1, 3);

        Assertions.assertThat(names(first)).containsExactly("Alder", "Birch", "Cedar");
    }

    @Test
    void parsePageTakesAtMostTheDigitsAnIntHolds() {
        Assertions.assertThat(ListQuery.parsePage("9".repeat(ListQuery.PAGE_DIGITS), Integer.MAX_VALUE)).isPresent();
        Assertions.assertThat(ListQuery.parsePage("9".repeat(ListQuery.PAGE_DIGITS + 1), Integer.MAX_VALUE)).isEmpty();
    }
}
