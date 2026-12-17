package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordInvestigationEntryMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardContents;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardRows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardScreen;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseSection;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.ClaimCaseConfirmMenu;

/**
 * What the case screens share that the engine does not: leaving or deleting a case, opening one by
 * the board's rule, and the case's status line.
 */
public final class CaseScreens {

    private CaseScreens() {
    }

    /**
     * Ends an action that takes case {@code caseId} off the detective's hands, such as solving it,
     * where {@link #afterLeaving} says. Main thread.
     */
    public static void leaveCase(@NotNull Player player, @NotNull InvestigationHost plugin, @NotNull UUID caseId,
                          @NotNull StatusLine status) {
        Outcome landing = afterLeaving(player, plugin, caseId, status);
        landing.ifAbsent().ifPresentOrElse(
                ifAbsent -> MenuNavigator.completeOnto(plugin, player, landing.status(), landing.match(),
                        landing.fallbackAt(), ifAbsent),
                () -> MenuNavigator.completeOnto(player, landing.status(), landing.match()));
    }

    /**
     * Where leaving case {@code caseId} lands - deleting it, solving it or dropping it - so nobody
     * lands back on a screen of the case they are done with: the case board when it is on the trail;
     * otherwise the nearest screen that is not about that case, such as the admin search results or a
     * player file's cases; otherwise a fresh board for a player who may see one; otherwise the nearest
     * screen on the trail, as every landing does. Main thread: it reads the trail as it is now.
     */
    public static @NotNull Outcome afterLeaving(@NotNull Player player, @NotNull InvestigationHost plugin,
                                         @NotNull UUID caseId, @NotNull StatusLine status) {
        Predicate<NavigableMenu> board = CaseBoardScreen.class::isInstance;
        if (MenuNavigator.onTrail(player, board)) {
            return Outcome.onto(status, board);
        }
        Predicate<NavigableMenu> elsewhere = menu -> !(menu instanceof SingleCaseScreen screen
                && screen.caseId().equals(caseId));
        if (MenuNavigator.onTrail(player, elsewhere) || !CaseBoardMenu.mayOpen(player)) {
            return Outcome.onto(status, elsewhere);
        }
        return Outcome.onto(status, board, () -> CaseBoardMenu.load(player, plugin));
    }

    /**
     * Opens a case the way a row in {@code section} opens it for this player now: claim it, change
     * it, or read it, where {@code placement} says. The board opens on top of itself; a command opens
     * the case as a fresh trail. The player's permissions are read at the click, since they can change
     * while a screen sits open.
     */
    public static void openFromBoard(@NotNull Player player, @NotNull InvestigationHost plugin,
                                     @NotNull Investigation<?, ?> investigation, @NotNull CaseSection section,
                                     @NotNull MenuNavigator.Placement placement) {
        open(player, plugin, investigation, CaseBoardRows.mayOpen(CaseBoardRows.Viewer.of(player), section), placement);
    }

    /** Opens a case as {@code opening} says, where {@code placement} says. */
    private static void open(@NotNull Player player, @NotNull InvestigationHost plugin,
                             @NotNull Investigation<?, ?> investigation, @NotNull CaseBoardRows.Opening opening,
                             @NotNull MenuNavigator.Placement placement) {
        switch (opening) {
            case CLAIM -> MenuNavigator.show(plugin, player, placement,
                    Pending.now(ClaimCaseConfirmMenu.forCase(plugin, investigation)));
            case CHANGE -> InvestigationScreens.open(player, plugin, investigation, placement);
            case READ_ONLY -> {
                if (investigation instanceof MurderInvestigation murder) {
                    InvestigationScreens.openForReview(player, plugin, murder, placement);
                }
            }
            case NONE -> player.closeDialog();
        }
    }

    /**
     * Opens a case the way the player's own case board would ({@link CaseBoardContents#opensFor}),
     * where {@code placement} says, or runs {@code otherwise} when their board would open nothing.
     */
    public static void openFromBoardOr(@NotNull Player player, @NotNull InvestigationHost plugin,
                                       @NotNull Investigation<?, ?> investigation,
                                       @NotNull MenuNavigator.Placement placement, @NotNull Runnable otherwise) {
        openAsOr(player, plugin, investigation, CaseBoardRows.Viewer.of(player), placement, otherwise);
    }

    /**
     * {@link #openFromBoardOr}, by what a row in the case's section opens for {@code viewer}, which a
     * staff screen widens to read an unclaimed case by its own gate.
     */
    private static void openAsOr(@NotNull Player player, @NotNull InvestigationHost plugin,
                                 @NotNull Investigation<?, ?> investigation, @NotNull CaseBoardRows.Viewer viewer,
                                 @NotNull MenuNavigator.Placement placement, @NotNull Runnable otherwise) {
        CaseBoardRows.Opening opening = CaseBoardContents.sectionFor(player, investigation)
                .map(section -> CaseBoardRows.mayOpen(viewer, section))
                .orElse(CaseBoardRows.Opening.NONE);
        if (opening == CaseBoardRows.Opening.NONE) {
            otherwise.run();
            return;
        }
        open(player, plugin, investigation, opening, placement);
    }

    /**
     * Opens the case {@code caseId} from a row on a staff screen, such as the admin search results, on
     * top of that screen. The case is looked up again, and opened the way the player's own case board
     * would open it, except that an unclaimed case opens read-only for anybody {@code mayRead} lets in.
     * A case the board would not open for them opens as what the record of {@code playerName} says
     * about it, since the staff screen is their way in. A case that has left play since the row was
     * drawn shows the screen again under {@link #refreshGone}'s line.
     *
     * @param mayRead the opening screen's own gate, such as {@code permitted} of the admin search
     *                results: it lets the player read an unclaimed case, and gates the record summary
     *                that stands in for a case the board would not open
     */
    public static void openById(@NotNull Player player, @NotNull InvestigationHost plugin, @NotNull UUID caseId,
                                @NotNull String playerName, @NotNull Predicate<Player> mayRead) {
        Optional<Investigation<?, ?>> found = plugin.investigationManager().getInvestigation(caseId);
        if (found.isEmpty()) {
            refreshGone(player, plugin);
            return;
        }
        Investigation<?, ?> investigation = found.orElseThrow();
        openAsOr(player, plugin, investigation, CaseBoardRows.Viewer.of(player).readingToo(mayRead.test(player)),
                MenuNavigator.Placement.ON_TOP,
                () -> RecordInvestigationEntryMenu.open(player, plugin.recordHost(), investigation, playerName, mayRead));
    }

    /**
     * Shows the screen the player is on again under the dialog style's case-gone line: what a row
     * outside the case board does when the case it opens has left play.
     */
    public static void refreshGone(@NotNull Player player, @NotNull InvestigationHost plugin) {
        MenuNavigator.refresh(player, StatusLine.error(plugin.dialogStyle().caseGoneStatus()));
    }

    /**
     * Opens the case {@code caseId} from a row on the case board, by the section {@code sectionOf} puts
     * it in now, on top of the board. A case that has left play, or that {@code sectionOf} puts in no
     * section, shows the board again under {@code gone}.
     */
    public static void openById(@NotNull Player player, @NotNull InvestigationHost plugin, @NotNull UUID caseId,
                         @NotNull Function<Investigation<?, ?>, Optional<CaseSection>> sectionOf,
                         @NotNull Supplier<StatusLine> gone) {
        Optional<Investigation<?, ?>> investigation = plugin.investigationManager().getInvestigation(caseId);
        Optional<CaseSection> section = investigation.flatMap(sectionOf);
        if (section.isEmpty()) {
            MenuNavigator.refresh(player, gone.get());
            return;
        }
        openFromBoard(player, plugin, investigation.orElseThrow(), section.orElseThrow(), MenuNavigator.Placement.ON_TOP);
    }

    /**
     * The values a case screen's title is bound with: the two cheap ones. A screen's title is also
     * its Back label on every screen opened from it, so it is read far more often than the case's
     * whole placeholder set, which walks the fight and resolves names, is worth working out.
     */
    public static @NotNull Map<String, String> titlePlaceholders(@NotNull Investigation<?, ?> investigation) {
        return Map.of(
                "%case_reference%", CaseReference.label(investigation.uniqueIdentifier()),
                "%investigation_title%", InvestigationTitles.display(investigation.title()));
    }

    /**
     * The status line of a case, from a template that names {@code %investigation_status%}. The
     * status carries its own colour, so it is inlined before the template is parsed; bound as a
     * value its tags would be shown instead of applied.
     */
    public static @NotNull Component statusLine(@NotNull ScreenText<?> text,
                                         @NotNull String template,
                                         @NotNull Investigation<?, ?> investigation) {
        return text.text(MiniMessageUtil.composeTemplate(template,
                Map.of("%investigation_status%", DisplayValues.statusMarkup(investigation.status()))));
    }
}
