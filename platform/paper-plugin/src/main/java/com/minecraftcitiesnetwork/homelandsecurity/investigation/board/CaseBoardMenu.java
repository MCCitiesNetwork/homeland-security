package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;

/**
 * The hub a detective opens to decide what to work on.
 * <p>
 * An {@link EmergencyReportDto} carries an investigation id, so an unclaimed report is a case
 * nobody has taken, and it is listed here beside the cases that are taken.
 * <p>
 * One button per {@link CaseSection}, each opening that section's own screen. A section the viewer
 * may not see, or that has nothing in it, gets no button. A find box takes a case reference or a
 * player's name, and finds only among the cases the board holds for this viewer.
 */
public class CaseBoardMenu implements CaseBoardScreen {

    /**
     * Who may open the board: anyone holding one of these. Home's button, {@code /cases},
     * {@code /hs emergency menu} and {@code /hs investigation} all ask this rule, and so does the
     * board itself, through {@link #permitted}.
     */
    public static final @NotNull List<HomelandSecurityPermission> PERMISSIONS =
            List.of(HomelandSecurityPermission.DETECTIVE, HomelandSecurityPermission.INVESTIGATION_LIST);

    private static final @NotNull String FIND_INPUT = "find";

    private final @NotNull InvestigationHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull CaseBoardContents contents;
    /** What is in the find box: set to what was typed before a find, so a refusal shows it again. */
    private @NotNull String find;

    private CaseBoardMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Player viewer,
            @NotNull CaseBoardContents contents,
            @NotNull String find) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.contents = contents;
        this.find = find;
    }

    /**
     * The board, once everything the viewer may see is gathered. The outstanding reports are fetched
     * first: a menu built before its data arrives renders empty and stays that way. Also what a
     * landing opens when the board is not on the trail.
     */
    public static @NotNull Pending<CaseBoardContents> load(@NotNull Player viewer, @NotNull InvestigationHost plugin) {
        return new Pending<>(CaseBoardContents.gather(viewer, plugin),
                contents -> Opening.screen(new CaseBoardMenu(plugin, viewer, contents, "")));
    }

    /** Shows the hub as the start of a fresh trail. */
    public static void open(@NotNull Player viewer, @NotNull InvestigationHost plugin) {
        open(viewer, plugin, MenuNavigator.Placement.ROOT);
    }

    /** As {@link #open(Player, InvestigationHost)}, where {@code placement} says: on top of Home, for one. */
    public static void open(@NotNull Player viewer, @NotNull InvestigationHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        if (plugin.findInvestigationManager().isEmpty()) {
            MenuNavigator.notReady(plugin, viewer, placement);
            return;
        }
        MenuNavigator.show(plugin, viewer, placement, load(viewer, plugin));
    }

    /**
     * Rebuilt from the case list as it stands now, so returning after claiming one does not still
     * count it as unclaimed, with the find box as it was. The reports themselves are read again on
     * the next {@link #open}.
     */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new CaseBoardMenu(plugin, viewer, contents.refreshed(viewer, plugin), find);
    }

    @Override
    public @NotNull Component subject() {
        return config().title();
    }

    /** Whether {@code player} holds one of {@link #PERMISSIONS}. */
    public static boolean mayOpen(@NotNull Permissible player) {
        return PERMISSIONS.stream().anyMatch(permission -> permission.has(player));
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return mayOpen(player);
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        CaseBoardMenuConfig config = config();
        DialogStyle current = plugin.dialogStyle();
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, config.area(), config.title()),
                status,
                List.of(contents.isEmpty()
                        ? MenuDialogs.text(current, config.text(config.settings().nothingMiniMessage()))
                        : MenuDialogs.noLine()),
                contents.isEmpty() ? List.of() : List.of(findInput(current, config)),
                buttons(current, config),
                MenuDialogs.backExit(current, viewer));
    }

    private @NotNull List<MenuButton> buttons(@NotNull DialogStyle current, @NotNull CaseBoardMenuConfig config) {
        List<MenuButton> buttons = sectionButtons(current, config);
        if (!contents.isEmpty()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.ACTION, config.text(config.settings().findLabel()),
                    this::find));
        }
        return buttons;
    }

    private @NotNull DialogInput findInput(@NotNull DialogStyle current, @NotNull CaseBoardMenuConfig config) {
        return MenuDialogs.textBox(current, FIND_INPUT, config.text(config.settings().findInputLabel()),
                find, config.settings().findInputMaxLength());
    }

    /**
     * Finds what was typed among the cases the board holds for this viewer. The exact name of a player
     * the server knows is that player. Otherwise a reference to one case opens it the way the case's
     * own list would. Anything else, a reference that starts two cases included, is taken as a player's
     * name, which is looked up off the main thread, and lists every case that names that player. Only
     * a name nobody has is refused, as ambiguous when it started two references.
     */
    private void find(@NotNull Player player, @NotNull DialogResponseView response) {
        String typed = MenuDialogs.typed(response, FIND_INPUT, config().settings().findInputMaxLength());
        find = typed;
        CaseBoardMenuConfig config = config();
        if (typed.isEmpty()) {
            refuse(player, StatusLine.error(config.text(config.settings().findBlankStatusMiniMessage())));
            return;
        }

        List<Investigation<?, ?>> byReference = CaseFind.byReferenceUnlessPlayer(contents.cases(),
                        Investigation::uniqueIdentifier, typed, PlayerTargetResolver::knowsName)
                .stream()
                .filter(investigation -> contents.sectionOf(investigation).isPresent())
                .toList();
        if (byReference.size() == 1) {
            Investigation<?, ?> found = byReference.getFirst();
            CaseScreens.openFromBoard(player, plugin, found, contents.sectionOf(found).orElseThrow(),
                    MenuNavigator.Placement.ON_TOP);
            return;
        }

        boolean ambiguous = byReference.size() > 1;
        MenuNavigator.show(plugin, player, MenuNavigator.Placement.ON_TOP,
                PlayerTargetResolver.resolve(plugin::accountLookups, plugin::homelandDatabase, typed),
                target -> target.map(found -> named(player, found))
                        .orElseGet(() -> Opening.refused(StatusLine.error(ambiguous
                                ? config().findAmbiguousStatus(typed)
                                : config().findUnknownStatus(typed)))));
    }

    /** Lists the cases naming the player found, or refuses saying why there are none. */
    private @NotNull Opening named(@NotNull Player player, @NotNull PlayerTargetResolver.ResolvedTarget target) {
        String name = PlayerNames.displayName(target.uniqueIdentifier(), target.name());
        CaseFindResultsMenu results = new CaseFindResultsMenu(plugin, player, contents, target.uniqueIdentifier(), name,
                ListView.FIRST);
        return results.holdsNothing()
                ? Opening.refused(StatusLine.error(config().findNoCasesStatus(name)))
                : Opening.screen(results);
    }

    /** The board again, with what was typed still in the find box and a red line at the top. */
    private void refuse(@NotNull Player player, @NotNull StatusLine status) {
        MenuNavigator.replace(player, reopen(), status);
    }

    private @NotNull CaseBoardMenuConfig config() {
        return plugin.caseBoardMenuConfig();
    }

    private @NotNull List<MenuButton> sectionButtons(@NotNull DialogStyle current, @NotNull CaseBoardMenuConfig config) {
        List<MenuButton> buttons = new ArrayList<>();
        for (CaseSection section : CaseSection.values()) {
            int count = contents.countFor(section);
            if (count == 0 || !section.visibleTo(viewer)) {
                continue;
            }
            buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, config.sectionLabel(section, count),
                    (player, _) -> CaseSectionMenu.openFrom(player, plugin, section, contents)));
        }
        return buttons;
    }
}
