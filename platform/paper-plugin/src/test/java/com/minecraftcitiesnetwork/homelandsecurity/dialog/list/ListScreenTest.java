package com.minecraftcitiesnetwork.homelandsecurity.dialog.list;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import io.papermc.paper.dialog.DialogResponseView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

/**
 * A list of 20 named rows, with a find box and one option, paged 7 at a time as the shipped style
 * pages. Each screen the list shows records the status it was shown with, in place of a dialog.
 */
class ListScreenTest {

    /** A plugin nothing was stubbed on, for code that only needs to be handed one. */
    private static final HomelandSecurity UNUSED_PLUGIN = Plugins.mock();

    private record Row(String name, int points) {}

    private static final List<String> NAMES = List.of(
            "Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper",
            "Kauri", "Larch", "Maple", "Nutmeg", "Oak", "Pine", "Quince", "Rowan", "Spruce", "Teak");

    private static final String POINTS = "points";

    private final List<Row> rows = new ArrayList<>();
    private final List<Shown> shown = new ArrayList<>();
    private Player viewer;
    private final List<TreeList> showAtAsked = new ArrayList<>();
    /** Whether the rows' names are known yet; a {@link TreeList#showAt} learns them when they are not. */
    private boolean namesKnown = true;

    private record Shown(TreeList screen, @NotNull StatusLine status) {}

    @BeforeEach
    void setUp() {
        for (int i = 0; i < NAMES.size(); i++) {
            rows.add(new Row(NAMES.get(i), i * 7 + 3));
        }
        viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(UUID.randomUUID());
        MenuNavigator.openRoot(viewer, new TreeList(ListView.FIRST));
        shown.clear();
    }

    @AfterEach
    void forget() {
        MenuNavigator.forget(viewer);
    }

    @Test
    void theFirstViewShowsPageOneWithEveryOptionOnItsFirstChoice() {
        ListPage<Row> page = new TreeList(ListView.FIRST).shown();

        Assertions.assertThat(page.items()).extracting(Row::name).startsWith("Alder").hasSize(7);
        Assertions.assertThat(page.pages()).isEqualTo(3);
    }

    @Test
    void anOptionChosenInTheViewNarrowsTheList() {
        ListPage<Row> page = new TreeList(ListView.choosing(POINTS, "over-fifty")).shown();

        Assertions.assertThat(page.matches()).isEqualTo(13);
        Assertions.assertThat(page.total()).isEqualTo(20);
    }

    @Test
    void aPageTurnReplacesTheScreenWithTheSameViewAtThatPage() {
        TreeList list = new TreeList(new ListView("e", Map.of(POINTS, "over-fifty"), 1));

        list.turnTo(viewer, 2);

        TreeList next = last().screen();
        Assertions.assertThat(next.view).isEqualTo(new ListView("e", Map.of(POINTS, "over-fifty"), 2));
        Assertions.assertThat(last().status()).isEqualTo(StatusLine.none());
        Assertions.assertThat(MenuNavigator.hasPrevious(viewer)).isFalse();
    }

    @Test
    void applyReadsTheFindBoxAndTheOptionsAndGoesToPageOne() {
        TreeList list = new TreeList(ListView.FIRST.atPage(3));

        list.apply(viewer, response(" Ar ", "over-fifty", ""));

        Assertions.assertThat(last().screen().view).isEqualTo(new ListView("Ar", Map.of(POINTS, "over-fifty"), 1));
    }

    @Test
    void applyGoesToATypedPageOfTheNewList() {
        new TreeList(ListView.FIRST).apply(viewer, response("", "all", " 3 "));

        Assertions.assertThat(last().screen().view.page()).isEqualTo(3);
        Assertions.assertThat(last().screen().shown().page()).isEqualTo(3);
        Assertions.assertThat(last().status()).isEqualTo(StatusLine.none());
    }

    @Test
    void aTypedPagePastTheNewListsEndShowsThisListAgainWithARedLine() {
        TreeList list = new TreeList(ListView.FIRST);

        // Over fifty points leaves 13 rows: two pages.
        list.apply(viewer, response("", "over-fifty", "3"));

        Assertions.assertThat(last().screen()).isSameAs(list);
        Assertions.assertThat(last().status()).isNotEqualTo(StatusLine.none());
        Assertions.assertThat(last().status().kind()).isEqualTo(StatusLine.Kind.ERROR);
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(last().status().text()))
                .isEqualTo("Go to page: type a number from 1 to 2.");
    }

    @Test
    void aTypedPageThatIsNotANumberShowsThisListAgainWithARedLine() {
        TreeList list = new TreeList(ListView.FIRST);

        list.apply(viewer, response("", "all", "two"));

        Assertions.assertThat(last().screen()).isSameAs(list);
        Assertions.assertThat(last().status().kind()).isEqualTo(StatusLine.Kind.ERROR);
    }

    @Test
    void aTypedPageIsWorkedOutOnlyOnceShowAtHasTheNames() {
        namesKnown = false;

        new TreeList(ListView.FIRST).apply(viewer, response("Alder", "all", "1"));

        Assertions.assertThat(last().status()).isEqualTo(StatusLine.none());
        Assertions.assertThat(last().screen().shown().items()).extracting(Row::name).containsExactly("Alder");
    }

    @Test
    void aPageTurnAndApplyLandThroughShowAt() {
        TreeList list = new TreeList(ListView.FIRST);

        list.turnTo(viewer, 2);
        list.apply(viewer, response("", "all", ""));

        Assertions.assertThat(showAtAsked).extracting(TreeList::view).extracting(ListView::page).containsExactly(2, 1);
    }

    @Test
    void aLookupWithNothingToLookUpShowsTheNextViewAtOnce() {
        TreeList list = new TreeList(ListView.FIRST);
        TreeList next = new TreeList(ListView.FIRST.atPage(2));
        List<Map<UUID, String>> learned = new ArrayList<>();

        list.replaceAfterLookup(UNUSED_PLUGIN, viewer, next, Set.of(), learned::add);

        Assertions.assertThat(last().screen()).isSameAs(next);
        Assertions.assertThat(learned).isEmpty();
    }

    @Test
    void thePageIsWorkedOutOnce() {
        TreeList list = new TreeList(ListView.FIRST);

        Assertions.assertThat(list.shown()).isSameAs(list.shown());
        Assertions.assertThat(list.itemsAsked).isEqualTo(1);
    }

    private @NotNull Shown last() {
        return shown.getLast();
    }

    private static @NotNull DialogResponseView response(String find, String points, String page) {
        DialogResponseView response = Mockito.mock(DialogResponseView.class);
        Mockito.when(response.getText(ListScreen.FIND_INPUT)).thenReturn(find);
        Mockito.when(response.getText(POINTS)).thenReturn(points);
        Mockito.when(response.getText(ListScreen.PAGE_INPUT)).thenReturn(page);
        return response;
    }

    private record Titles(String titleArea, String titleSubject) implements ScreenSettings {
    }

    private final class TreeList extends ListScreen<Row> {

        int itemsAsked;

        TreeList(ListView view) {
            super(DialogStyles::style, ListScreenTest.this.viewer, view);
        }

        @Override
        protected @NotNull Collection<Row> items() {
            itemsAsked++;
            return rows;
        }

        @Override
        protected @NotNull ListScreen<Row> at(@NotNull ListView view) {
            return new TreeList(view);
        }

        @Override
        protected @NotNull ScreenText<?> text() {
            return new ScreenText<>(new Titles("TREES", "All"), Map.of());
        }

        @Override
        protected @NotNull ListRow row(@NotNull Row item) {
            return ListRow.text(Component.text(item.name()));
        }

        @Override
        protected @NotNull Component emptyLine() {
            return Component.text("No trees.");
        }

        @Override
        protected @NotNull Optional<Component> findLabel() {
            return Optional.of(Component.text("Find a tree"));
        }

        @Override
        protected @NotNull String searchText(@NotNull Row item) {
            return namesKnown ? item.name() : PlayerNames.unknownName();
        }

        @Override
        protected @NotNull List<ListOption> options() {
            return List.of(new ListOption(POINTS, Component.text("Points"), List.of(
                    new ListOption.Choice("all", Component.text("All")),
                    new ListOption.Choice("over-fifty", Component.text("Over fifty")))));
        }

        @Override
        protected @NotNull ListQuery<Row> query(@NotNull ListView view) {
            List<Predicate<Row>> filters = options().getFirst().chosen(view).equals("over-fifty")
                    ? List.of(row -> row.points() > 50)
                    : List.of();
            return new ListQuery<>(view.find(), filters, Comparator.comparing(Row::name), view.page());
        }

        ListView view() {
            return view;
        }

        @Override
        protected void showAt(@NotNull Player player, @NotNull ListScreen<Row> next) {
            showAtAsked.add((TreeList) next);
            namesKnown = true;
            super.showAt(player, next);
        }

        @Override
        public void showTo(@NotNull Player player, @NotNull StatusLine status) {
            shown.add(new Shown(this, status));
        }
    }
}
