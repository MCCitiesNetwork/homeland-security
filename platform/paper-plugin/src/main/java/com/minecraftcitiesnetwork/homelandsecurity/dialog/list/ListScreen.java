package com.minecraftcitiesnetwork.homelandsecurity.dialog.list;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.profile.NameLookups;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A screen that lists items a page at a time.
 * <p>
 * It holds a {@link ListView} - the find text, the choice in each option, and the page - and draws
 * everything a list shares: the count, the empty and no-match lines, the page line when there is more
 * than one page, the find box, the options, the go-to-page box, Apply, and Previous and Next. A
 * mistyped page shows the list again under a red line. The subclass gives the items, how a row
 * reads, and the text only it has.
 * <p>
 * A plain paged list overrides nothing about finding: with no {@link #findLabel()} and no
 * {@link #options()} it has no inputs and no Apply, only Previous and Next.
 * <p>
 * The page is worked out once per screen, on the main thread, the first time it is needed.
 *
 * @param <T> what the list holds
 */
public abstract class ListScreen<T> implements NavigableMenu {

    /** The find box's id. */
    protected static final @NotNull String FIND_INPUT = "find";

    /** The go-to-page box's id. */
    protected static final @NotNull String PAGE_INPUT = "page";

    /** The most characters the find box takes. */
    public static final int FIND_MAX_LENGTH = 64;

    protected final @NotNull Supplier<DialogStyle> style;
    protected final @NotNull Player viewer;
    protected final @NotNull ListView view;

    private @Nullable ListPage<T> shown;

    /**
     * The page typed into the go-to-page box this view was made from, checked against the page it
     * lands on just before it is shown; {@code null} when none was typed. Checked then and not when
     * Apply is clicked, because the page count can depend on names a {@link #showAt} looks up first.
     */
    private @Nullable Integer typedPage;

    /**
     * @param style  the dialog style, read each time the screen renders
     * @param viewer who the list is shown to
     * @param view   what it shows
     */
    protected ListScreen(@NotNull Supplier<DialogStyle> style, @NotNull Player viewer, @NotNull ListView view) {
        this.style = style;
        this.viewer = viewer;
        this.view = view;
    }

    // ------------------------------------------------------------------ what the subclass gives

    /** Every item the list holds, before finding and filtering. */
    protected abstract @NotNull Collection<T> items();

    /** This screen showing {@code view}, read from current state. */
    protected abstract @NotNull ListScreen<T> at(@NotNull ListView view);

    /** The screen's text, whose title gives the default {@link #area()} and {@link #subject()}. */
    protected abstract @NotNull ScreenText<?> text();

    /** The area part of the title: the text's area by default. The subject part is {@link #subject()}. */
    protected @NotNull Component area() {
        return text().area();
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    /** How one item reads, and what clicking it does. */
    protected abstract @NotNull ListRow row(@NotNull T item);

    /** The line shown when the list holds nothing at all. */
    protected abstract @NotNull Component emptyLine();

    /** The line shown when the list holds items but none match. The empty line by default. */
    protected @NotNull Component noMatchesLine() {
        return emptyLine();
    }

    /** How many items there are or match, above the rows. None by default. */
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<T> page) {
        return Optional.empty();
    }

    /** The find box's label; empty, the default, for a list with no find box. */
    protected @NotNull Optional<Component> findLabel() {
        return Optional.empty();
    }

    /** The text the find box is matched against. Asked only while something is typed in it. */
    protected @NotNull String searchText(@NotNull T item) {
        return "";
    }

    /** The options above the rows, in order. None by default. */
    protected @NotNull List<ListOption> options() {
        return List.of();
    }

    /**
     * What {@code view} asks the items for. The default finds by {@link #searchText} and keeps the
     * items in the order given; a list with options or an order of its own overrides it, reading
     * each option with {@link ListOption#chosen}.
     */
    protected @NotNull ListQuery<T> query(@NotNull ListView view) {
        return new ListQuery<>(view.find(), List.of(), ListQuery.keepOrder(), view.page());
    }

    /** Lines of the screen's own above the count, such as a total owed. None by default. */
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
        return List.of();
    }

    /** Buttons above the rows: screens to open. None by default. */
    protected @NotNull List<? extends MenuButton> buttonsAbove(@NotNull DialogStyle style) {
        return List.of();
    }

    /** Buttons below the paging and Apply: the screen's own actions. None by default. */
    protected @NotNull List<? extends MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        return List.of();
    }

    /** The exit. Back by default. */
    protected @NotNull MenuButton exit(@NotNull DialogStyle style) {
        return MenuDialogs.backExit(style, viewer);
    }

    /**
     * Shows {@code next}, another view of this list, in place of this one. A page turn or Apply
     * lands here. A list that has to look names up for the view it is turning to overrides this and
     * calls {@link #replaceAfterLookup}.
     */
    protected void showAt(@NotNull Player player, @NotNull ListScreen<T> next) {
        replaceChecked(player, next);
    }

    // ------------------------------------------------------------------ what the list does

    /** The page this screen shows, worked out the first time it is asked for. */
    protected final @NotNull ListPage<T> shown() {
        if (shown == null) {
            shown = query(view).apply(items(), this::searchText, style.get().listPageSize());
        }
        return shown;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return at(view);
    }

    @Override
    public final @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = style.get();
        ListPage<T> page = shown();

        List<DialogBody> body = new ArrayList<>(header(current));
        List<MenuButton> buttons = new ArrayList<>(buttonsAbove(current));
        if (page.total() == 0) {
            body.add(MenuDialogs.text(current, emptyLine()));
        } else {
            body.add(countLine(page).map(line -> MenuDialogs.text(current, line)).orElseGet(MenuDialogs::noLine));
            body.add(page.matches() == 0 ? MenuDialogs.text(current, noMatchesLine()) : MenuDialogs.noLine());
        }
        for (T item : page.items()) {
            ListRow row = row(item);
            row.click().ifPresentOrElse(
                    click -> buttons.add(row.tooltip()
                            .map(tooltip -> MenuDialogs.button(current, ButtonRole.ROW, row.label(), tooltip, click))
                            .orElseGet(() -> MenuDialogs.button(current, ButtonRole.ROW, row.label(), click))),
                    () -> body.add(MenuDialogs.text(current, row.label())));
        }
        body.add(page.showsPageCount()
                ? MenuDialogs.text(current, current.pageInfo(page.page(), page.pages())) : MenuDialogs.noLine());

        buttons.add(page.page() > 1 ? MenuDialogs.button(current, ButtonRole.PAGING, current.previousPageLabel(),
                (player, _) -> turnTo(player, page.page() - 1)) : MenuButton.none());
        buttons.add(page.page() < page.pages() ? MenuDialogs.button(current, ButtonRole.PAGING,
                current.nextPageLabel(),
                (player, _) -> turnTo(player, page.page() + 1)) : MenuButton.none());

        List<DialogInput> inputs = inputs(current, page);
        if (!inputs.isEmpty()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.ACTION, current.applyLabel(), this::apply));
        }
        buttons.addAll(buttonsBelow(current));

        return MenuDialogs.screen(this, current, Breadcrumb.title(current, area(), subject()), status, body, inputs,
                buttons, exit(current));
    }

    /** The find box, the options and the go-to-page box, for a list that holds anything and finds. */
    private @NotNull List<DialogInput> inputs(@NotNull DialogStyle current, @NotNull ListPage<T> page) {
        Optional<Component> findLabel = findLabel();
        List<ListOption> options = options();
        List<DialogInput> inputs = new ArrayList<>();
        if (page.total() == 0 || (findLabel.isEmpty() && options.isEmpty())) {
            return inputs;
        }
        findLabel.ifPresent(label -> inputs.add(MenuDialogs.textBox(current, FIND_INPUT, label, view.find(), FIND_MAX_LENGTH)));
        for (ListOption option : options) {
            String chosen = option.chosen(view);
            List<SingleOptionDialogInput.OptionEntry> entries = option.choices().stream()
                    .map(choice -> SingleOptionDialogInput.OptionEntry.create(choice.id(), choice.label(), choice.id().equals(chosen)))
                    .toList();
            inputs.add(DialogInput.singleOption(option.key(), current.bodyWidth(), entries, option.label(), true));
        }
        if (page.showsPageCount()) {
            inputs.add(MenuDialogs.textBox(current, PAGE_INPUT, current.pageInputLabel(page.pages()), "",
                    ListQuery.PAGE_DIGITS));
        }
        return inputs;
    }

    /** Shows another page of the same view. */
    final void turnTo(@NotNull Player player, int page) {
        showAt(player, at(view.atPage(page)));
    }

    /**
     * Shows {@code next} in place of this list once the names it needs are in: at once when
     * {@code unresolved} is empty, and otherwise after looking them up off the main thread, under
     * the loading screen. {@code learn} runs on the main thread, before {@code next} is shown, with
     * a name for each of {@code unresolved} that has an answer: the one found, or
     * {@link PlayerNames#unknownName()} for nobody by that id, so keeping it means it is not asked for
     * again. A player whose lookup failed or ran out of time is left out, so the next look asks again.
     * For a {@link #showAt} whose find or page reads names the list does not have yet.
     */
    protected final void replaceAfterLookup(@NotNull DialogHost plugin,
                                            @NotNull Player player,
                                            @NotNull ListScreen<T> next,
                                            @NotNull Collection<UUID> unresolved,
                                            @NotNull Consumer<Map<UUID, String>> learn) {
        if (unresolved.isEmpty()) {
            replaceChecked(player, next);
            return;
        }
        Set<UUID> asked = Set.copyOf(unresolved);
        MenuNavigator.show(plugin, player, MenuNavigator.Placement.REPLACE,
                NameLookups.lookUpPlayers(plugin::accountLookups, plugin::homelandDatabase, asked), found -> {
                    learn.accept(found.keptAs(PlayerNames.unknownName()));
                    return next.badTypedPage().map(Opening::refused).orElseGet(() -> Opening.screen(next));
                });
    }

    /** {@code next} in place of this list, or this list again under a red line when its typed page is not a page of it. */
    private void replaceChecked(@NotNull Player player, @NotNull ListScreen<T> next) {
        next.badTypedPage().ifPresentOrElse(
                badPage -> MenuNavigator.replace(player, this, badPage),
                () -> MenuNavigator.replace(player, next));
    }

    /**
     * The red line for a typed page that is not a number from 1 to this list's last page, or empty
     * when the page is fine or none was typed. Works out the page, so ask it only once the names the
     * list reads are in.
     */
    private @NotNull Optional<StatusLine> badTypedPage() {
        if (typedPage == null) {
            return Optional.empty();
        }
        ListPage<T> landed = shown();
        return typedPage >= 1 && landed.page() == typedPage ? Optional.empty()
                : Optional.of(StatusLine.error(style.get().badPageStatus(landed.pages())));
    }

    /**
     * Shows the list with what was typed and chosen. A typed page goes to that page of the new list;
     * a page that is not a number from 1 to the new list's last shows this list again under a red
     * line saying so. The new list's page is checked only once {@link #showAt} has the names it
     * needs, so a page is never worked out from names still missing.
     */
    final void apply(@NotNull Player player, @NotNull DialogResponseView response) {
        Map<String, String> choices = new HashMap<>(view.choices());
        for (ListOption option : options()) {
            List<String> offered = option.choices().stream().map(ListOption.Choice::id).toList();
            MenuDialogs.chosen(response, option.key(), offered).ifPresent(id -> choices.put(option.key(), id));
        }
        String find = findLabel().isEmpty() ? view.find() : MenuDialogs.typed(response, FIND_INPUT, FIND_MAX_LENGTH);
        String typed = MenuDialogs.typed(response, PAGE_INPUT, TypedAmounts.WHOLE_NUMBER_READ_LENGTH);
        if (typed.isEmpty()) {
            showAt(player, at(new ListView(find, choices, 1)));
            return;
        }
        int asked = ListQuery.parsePage(typed, Integer.MAX_VALUE).orElse(0);
        ListScreen<T> next = at(new ListView(find, choices, Math.max(asked, 1)));
        next.typedPage = asked;
        showAt(player, next);
    }
}
