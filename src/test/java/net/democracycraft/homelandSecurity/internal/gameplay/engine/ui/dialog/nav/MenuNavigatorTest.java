package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MenuNavigatorTest {

    private static final StatusLine STATUS = StatusLine.ok(Component.text("You claimed this case."));
    private static final StatusLine FAILED = StatusLine.error(Component.text("That screen could not be loaded."));
    private static final Component CLOSE = Component.text("Close");
    private static final Component BACK = Component.text("Back to ");

    private final List<Player> players = new ArrayList<>();

    @AfterEach
    void forgetPlayers() {
        players.forEach(MenuNavigator::forget);
    }

    @Test
    void openingAScreenHandsItTheStatusAndKeepsNoneForLater() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        MenuNavigator.openRoot(player, board, STATUS);

        assertThat(board.statusShown).isEqualTo(STATUS);

        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.back(player);

        assertThat(board.reopened.statusShown).isNull();
        assertThat(board.reopened.shownTo).isSameAs(player);
    }

    @Test
    void replaceWithAStatusShowsItWithoutDeepeningTheTrail() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        MenuNavigator.open(player, new FakeMenu("Form"));
        FakeMenu refused = new FakeMenu("Form");

        MenuNavigator.replace(player, refused, STATUS);

        assertThat(refused.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Board")));
    }

    @Test
    void completeDropsTheConfirmationAndShowsTheScreenUnderIt() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Claim", true));

        MenuNavigator.complete(player, STATUS);

        assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
        assertThat(caseScreen.reopened.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Board")));
    }

    @Test
    void completeDropsEveryConfirmationOnTop() {
        Player player = player();
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Void", true));
        MenuNavigator.open(player, new FakeMenu("Are you sure", true));

        MenuNavigator.complete(player, STATUS);

        assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void completeOntoAMatchCutsTheTrailToIt() {
        Player player = player();
        FakeMenu board = new BoardMenu("Board");
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Solve", true));

        MenuNavigator.completeOnto(player, STATUS, BoardMenu.class::isInstance);

        assertThat(board.reopened.statusShown).isEqualTo(STATUS);
        assertThat(caseScreen.reopened).isNull();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void completeOntoAMatchStopsAtTheNearestInstance() {
        Player player = player();
        FakeMenu lowerBoard = new BoardMenu("Lower board");
        FakeMenu upperBoard = new BoardMenu("Upper board");
        MenuNavigator.openRoot(player, lowerBoard);
        MenuNavigator.open(player, upperBoard);
        MenuNavigator.open(player, new FakeMenu("Case"));

        MenuNavigator.completeOnto(player, STATUS, BoardMenu.class::isInstance);

        assertThat(upperBoard.reopened.statusShown).isEqualTo(STATUS);
        assertThat(lowerBoard.reopened).isNull();
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lower board")));
    }

    @Test
    void completeOntoAMatchNotOnTheTrailShowsTheScreenUnderTheConfirmation() {
        Player player = player();
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Claim", true));

        MenuNavigator.completeOnto(player, STATUS, BoardMenu.class::isInstance);

        assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void completeOntoWithAFallbackOpensItAsRootWhenTheTargetIsNotOnTheTrail() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Case"));
        MenuNavigator.open(player, new FakeMenu("Solve", true));
        FakeMenu standIn = new BoardMenu("Board");

        MenuNavigator.completeOnto(homeland(), player, STATUS, BoardMenu.class::isInstance,
                MenuNavigator.Placement.ROOT, () -> Pending.now(standIn));

        assertThat(standIn.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void completeOntoWithAFallbackLandsOnTheTargetWhenItIsOnTheTrail() {
        Player player = player();
        FakeMenu board = new BoardMenu("Board");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.open(player, new FakeMenu("Solve", true));
        FakeMenu standIn = new BoardMenu("Stand-in");

        MenuNavigator.completeOnto(homeland(), player, STATUS, BoardMenu.class::isInstance,
                MenuNavigator.Placement.ROOT, () -> Pending.now(standIn));

        assertThat(board.reopened.statusShown).isEqualTo(STATUS);
        assertThat(standIn.shownTo).isNull();
    }

    @Test
    void completeClosesWhenNothingIsLeft() {
        Player player = player();
        FakeMenu claim = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, claim);

        MenuNavigator.complete(player, STATUS);

        verify(player).closeDialog();
        assertThat(claim.reopened).isNull();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void completeClosesWithNoTrail() {
        Player player = player();

        MenuNavigator.complete(player, STATUS);

        verify(player).closeDialog();
    }

    @Test
    void backWithAParentGoesBackWhenThereIsAScreenUnder() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, new FakeMenu("History"));
        FakeMenu parent = new FakeMenu("Record");

        MenuNavigator.back(player, () -> parent);

        assertThat(board.reopened.shownTo).isSameAs(player);
        assertThat(parent.shownTo).isNull();
    }

    @Test
    void backWithAParentOpensItWhenNothingIsUnder() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("History"));
        FakeMenu parent = new FakeMenu("Record");

        MenuNavigator.back(player, () -> parent);

        assertThat(parent.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
        verify(player, never()).closeDialog();
    }

    @Test
    void backLabelNamesThePreviousSubject() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.open(player, new FakeMenu("Clues"));

        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Case")));
    }

    @Test
    void backLabelSaysCloseOnARoot() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));

        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void backLabelSaysCloseWithNoTrail() {
        assertThat(MenuNavigator.backLabel(player(), CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void completeOntoWithNoStatusShowsTheMatchRebuiltWithNone() {
        Player player = player();
        FakeMenu file = new FakeMenu("File");
        MenuNavigator.openRoot(player, file);
        MenuNavigator.open(player, new FakeMenu("Debts"));
        MenuNavigator.open(player, new FakeMenu("Debt"));

        MenuNavigator.completeOnto(homeland(), player, null, menu -> menu == file, MenuNavigator.Placement.ON_TOP,
                () -> Pending.now(new FakeMenu("New")));

        assertThat(file.reopened.shownTo).isSameAs(player);
        assertThat(file.reopened.statusShown).isNull();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void completeOntoWithAFallbackOnTopOpensItOverTheScreenLeft() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Debts"));
        MenuNavigator.open(player, new FakeMenu("Debt"));
        FakeMenu file = new FakeMenu("File");

        MenuNavigator.completeOnto(homeland(), player, null, _ -> false, MenuNavigator.Placement.ON_TOP,
                () -> Pending.now(file));

        assertThat(file.shownTo).isSameAs(player);
        assertThat(file.statusShown).isNull();
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Debt")));
    }

    @Test
    void showOpensALoadedScreenAtOnceWithNoLoadingScreen() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu wanted = new FakeMenu("Wanted");

        show(loading, player, MenuNavigator.Placement.ROOT, CompletableFuture.completedFuture(wanted));

        assertThat(wanted.shownTo).isSameAs(player);
        assertThat(loading.shownTo).isNull();
    }

    @Test
    void showPutsUpTheLoadingScreenThenReplacesIt() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu wanted = new FakeMenu("Wanted");
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(loading, player, MenuNavigator.Placement.ON_TOP, load);
        assertThat(loading.shownTo).isSameAs(player);

        load.complete(wanted);

        assertThat(wanted.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void showBuildsTheScreenFromWhatLoadedWithItsStatus() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        List<FakeMenu> built = new ArrayList<>();
        CompletableFuture<String> load = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ON_TOP, new Pending<>(load, name -> {
                    FakeMenu menu = new FakeMenu(name);
                    built.add(menu);
                    return Opening.screen(menu, STATUS);
                }), null);
        assertThat(built).isEmpty();

        load.complete("Board");

        assertThat(built).singleElement().satisfies(menu -> {
            assertThat(menu.shownTo).isSameAs(player);
            assertThat(menu.statusShown).isEqualTo(STATUS);
        });
    }

    @Test
    void replaceWhileLoadingKeepsTheScreenUnderUntilTheNewViewArrives() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        MenuNavigator.open(player, new FakeMenu("Debts, page 1"));
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu pageTwo = new FakeMenu("Debts, page 2");
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(loading, player, MenuNavigator.Placement.REPLACE, load);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Debts, page 1")));

        load.complete(pageTwo);

        assertThat(pageTwo.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void aFailedReplaceLandsOnTheScreenItWasAskedFrom() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        FakeMenu pageOne = new FakeMenu("Debts, page 1");
        MenuNavigator.open(player, pageOne);
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(new FakeMenu("Loading"), player, MenuNavigator.Placement.REPLACE, load);
        load.completeExceptionally(new IllegalStateException("database down"));

        assertThat(pageOne.reopened.statusShown).isEqualTo(FAILED);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void showDropsAScreenThatArrivesAfterThePlayerLeftTheLoadingScreen() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        FakeMenu wanted = new FakeMenu("Wanted");
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(new FakeMenu("Loading"), player, MenuNavigator.Placement.ON_TOP, load);
        MenuNavigator.back(player);
        load.complete(wanted);

        assertThat(wanted.shownTo).isNull();
        assertThat(home.reopened.shownTo).isSameAs(player);
    }

    @Test
    void aFailedLoadShowsTheScreenUnderTheLoadingScreenWithARedLine() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(new FakeMenu("Loading"), player, MenuNavigator.Placement.ON_TOP, load);
        load.completeExceptionally(new IllegalStateException("database down"));

        assertThat(home.reopened.statusShown).isEqualTo(FAILED);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aFailedLoadWithNothingUnderShowsTheRedLineOnTheLoadingScreen() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");

        show(loading, player, MenuNavigator.Placement.ROOT,
                CompletableFuture.failedFuture(new IllegalStateException("database down")));

        assertThat(loading.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aBuildThatOpensNothingIsAFailure() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT,
                new Pending<>(CompletableFuture.completedFuture("Board"), _ -> null), null);

        assertThat(loading.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aBuildThatThrowsIsAFailure() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ON_TOP, new Pending<>(CompletableFuture.completedFuture("Board"), _ -> {
                    throw new IllegalStateException("bug");
                }), null);

        assertThat(home.reopened.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aRefusalOfALoadedScreenShowsOnTheScreenItWasAskedFrom() {
        Player player = player();
        FakeMenu debts = new FakeMenu("My Debts");
        MenuNavigator.openRoot(player, debts);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(CompletableFuture.completedFuture(0L), _ -> Opening.refused(STATUS)), null);

        assertThat(debts.reopened.statusShown).isEqualTo(STATUS);
        assertThat(loading.shownTo).isNull();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefusalAfterLoadingShowsOnTheScreenUnderTheLoadingScreen() {
        Player player = player();
        FakeMenu status = new FakeMenu("My Status");
        MenuNavigator.openRoot(player, status);
        CompletableFuture<Long> load = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ON_TOP, new Pending<>(load, _ -> Opening.refused(STATUS)), null);
        load.complete(0L);

        assertThat(status.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefusedRootShowsTheLineOnTheLoadingScreen() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Something else"));
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT,
                new Pending<>(CompletableFuture.completedFuture(0L), _ -> Opening.refused(STATUS)), null);

        assertThat(loading.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void refuseShowsTheLineOnTheScreenItWasAskedFromWithoutLoadingAnything() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.refuse(homeland(), player, MenuNavigator.Placement.ON_TOP, STATUS);

        assertThat(home.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void notReadyShowsTheStylesNotReadyLine() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.notReady(homeland(), player, MenuNavigator.Placement.ON_TOP);

        assertThat(home.reopened.statusShown.success()).isFalse();
        assertThat(home.reopened.statusShown.text()).isEqualTo(DialogStyles.style().notReadyStatus());
    }

    @Test
    void aFallbackStatusGoesOnAScreenThatCarriesNone() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ROOT, Pending.now(board), STATUS);

        assertThat(board.statusShown).isEqualTo(STATUS);
    }

    @Test
    void aLoadThatLeadsToAnotherKeepsTheSameLoadingScreenUntilItIsIn() {
        Player player = player();
        FakeMenu lookup = new FakeMenu("Lookup");
        MenuNavigator.openRoot(player, lookup);
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<String> name = new CompletableFuture<>();
        CompletableFuture<FakeMenu> file = new CompletableFuture<>();
        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(name, _ -> Opening.then(new Pending<>(file, Opening::screen))), null);

        name.complete("Steve");

        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lookup")));
        FakeMenu steve = new FakeMenu("Steve");
        file.complete(steve);

        assertThat(steve.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lookup")));
    }

    @Test
    void aLoadThatLeadsToAnotherAlreadyInOpensItAtOnce() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Lookup"));
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu steve = new FakeMenu("Steve");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(CompletableFuture.completedFuture("Steve"), _ -> Opening.then(Pending.now(steve))), null);

        assertThat(loading.shownTo).isNull();
        assertThat(steve.shownTo).isSameAs(player);
    }

    @Test
    void aScreenThePlayerMayNotSeeIsNotOpenedAndTheDialogCloses() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        FakeMenu forbidden = new FakeMenu("Debts");
        forbidden.permitted = false;

        MenuNavigator.open(player, forbidden);

        assertThat(forbidden.shownTo).isNull();
        verify(player).closeDialog();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRootOrAReplacementThePlayerMayNotSeeIsNotShown() {
        Player player = player();
        FakeMenu forbiddenRoot = new FakeMenu("Voided");
        forbiddenRoot.permitted = false;
        MenuNavigator.openRoot(player, forbiddenRoot);
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        FakeMenu forbiddenView = new FakeMenu("Board");
        forbiddenView.permitted = false;

        MenuNavigator.replace(player, forbiddenView);

        assertThat(forbiddenRoot.shownTo).isNull();
        assertThat(forbiddenView.shownTo).isNull();
        verify(player, times(2)).closeDialog();
    }

    @Test
    void aLoadedScreenThePlayerMayNotSeeTakesTheLoadingScreenOffAndCloses() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> data = new CompletableFuture<>();
        show(loading, player, MenuNavigator.Placement.ON_TOP, data);
        FakeMenu forbidden = new FakeMenu("Debts");
        forbidden.permitted = false;

        data.complete(forbidden);

        assertThat(forbidden.shownTo).isNull();
        verify(player).closeDialog();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void backToAScreenThePlayerMayNoLongerSeeClosesTheDialog() {
        Player player = player();
        FakeMenu list = new FakeMenu("Voided");
        MenuNavigator.openRoot(player, list);
        MenuNavigator.open(player, new FakeMenu("Void"));
        list.permitted = false;

        MenuNavigator.back(player);

        assertThat(list.reopened).isNotNull();
        assertThat(list.reopened.shownTo).isNull();
        verify(player).closeDialog();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefreshOrAnActionEndingOnAScreenThePlayerMayNoLongerSeeClosesTheDialog() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        MenuNavigator.openRoot(player, board);
        board.permitted = false;

        MenuNavigator.refresh(player);

        assertThat(board.reopened).isNotNull();
        assertThat(board.reopened.shownTo).isNull();

        FakeMenu admin = new FakeMenu("Admin");
        MenuNavigator.openRoot(player, admin);
        MenuNavigator.open(player, new FakeMenu("Confirm", true));
        admin.permitted = false;

        MenuNavigator.complete(player, STATUS);

        // Passed over without being rebuilt: the landing asks the gate first.
        assertThat(admin.reopened).isNull();
        verify(player, times(2)).closeDialog();
    }

    @Test
    void anActionLandsOnTheNearestScreenUnderOnesThePlayerMayNotSee() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        FakeMenu forbidden = new FakeMenu("Debts");
        MenuNavigator.openRoot(player, results);
        MenuNavigator.open(player, forbidden);
        MenuNavigator.open(player, new FakeMenu("Confirm", true));
        forbidden.permitted = false;

        MenuNavigator.complete(player, STATUS);

        assertThat(results.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        verify(player, never()).closeDialog();
    }

    @Test
    void aMatchThePlayerMayNotSeeIsPassedOverForTheScreenLeftOnTop() {
        Player player = player();
        FakeMenu board = new BoardMenu("Board");
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Delete", true));
        board.permitted = false;

        MenuNavigator.completeOnto(player, STATUS, BoardMenu.class::isInstance);

        assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
        assertThat(board.reopened).isNull();
        verify(player, never()).closeDialog();
    }

    @Test
    void aFallbackThePlayerMayNotSeeLandsTheStatusOnTheTrailInstead() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        FakeMenu caseAdmin = new FakeMenu("Case Admin");
        MenuNavigator.openRoot(player, results);
        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.open(player, caseAdmin);
        MenuNavigator.open(player, new FakeMenu("Delete", true));
        FakeMenu board = new BoardMenu("Board");
        board.permitted = false;

        MenuNavigator.completeOnto(homeland(), player, STATUS, BoardMenu.class::isInstance,
                MenuNavigator.Placement.ROOT, () -> Pending.now(board));

        assertThat(board.shownTo).isNull();
        assertThat(caseAdmin.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Case")));
        verify(player, never()).closeDialog();
    }

    @Test
    void aFallbackStillLoadingKeepsTheTrailUnderItUntilItIsRefused() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        MenuNavigator.openRoot(player, results);
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> board = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT, true,
                new Pending<>(board, Opening::screen), STATUS);

        assertThat(loading.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Results")));

        FakeMenu forbidden = new BoardMenu("Board");
        forbidden.permitted = false;
        board.complete(forbidden);

        assertThat(forbidden.shownTo).isNull();
        assertThat(results.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        verify(player, never()).closeDialog();
    }

    @Test
    void aFallbackStillLoadingStillOpensAsTheRootWhenThePlayerMaySeeIt() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Case"));
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> board = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT, true,
                new Pending<>(board, Opening::screen), STATUS);
        FakeMenu loaded = new BoardMenu("Board");
        board.complete(loaded);

        assertThat(loaded.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aFallbackThatFailsToLoadLandsTheFailureOnTheTrail() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        MenuNavigator.openRoot(player, results);
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> board = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT, true,
                new Pending<>(board, Opening::screen), STATUS);
        board.completeExceptionally(new IllegalStateException("the database is down"));

        assertThat(results.reopened.statusShown).isEqualTo(FAILED);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void backToAScreenThatReloadsShowsTheLoadingScreenInItsPlaceThenWhatTheLoadBuilds() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();
        MenuNavigator.open(player, new ReloadingMenu("Board", reload(loading, load)));
        MenuNavigator.open(player, new FakeMenu("Case"));

        MenuNavigator.back(player);
        assertThat(loading.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));

        FakeMenu fresh = new FakeMenu("Board");
        load.complete(fresh);

        assertThat(fresh.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void aReloadThePlayerHasLeftIsDropped() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();
        MenuNavigator.open(player, new ReloadingMenu("Board", reload(new FakeMenu("Loading"), load)));
        MenuNavigator.open(player, new FakeMenu("Case"));

        MenuNavigator.back(player);
        MenuNavigator.back(player);
        FakeMenu fresh = new FakeMenu("Board");
        load.complete(fresh);

        assertThat(fresh.shownTo).isNull();
        assertThat(home.reopened.shownTo).isSameAs(player);
    }

    @Test
    void aFailedReloadShowsTheScreenAsItWasUnderTheFailedLine() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();
        FakeMenu board = new ReloadingMenu("Board", reload(new FakeMenu("Loading"), load));
        MenuNavigator.open(player, board);
        MenuNavigator.open(player, new FakeMenu("Case"));

        MenuNavigator.back(player);
        load.completeExceptionally(new IllegalStateException("database down"));

        assertThat(board.reopened.statusShown).isEqualTo(FAILED);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void anActionEndingOnAScreenThatReloadsKeepsItsStatusOnWhatTheLoadBuilds() {
        Player player = player();
        FakeMenu fresh = new FakeMenu("Board");
        MenuNavigator.openRoot(player, new ReloadingMenu("Board",
                reload(new FakeMenu("Loading"), CompletableFuture.completedFuture(fresh))));
        MenuNavigator.open(player, new FakeMenu("Claim", true));

        MenuNavigator.complete(player, STATUS);

        assertThat(fresh.statusShown).isEqualTo(STATUS);
    }

    @Test
    void onMainRunsAtOnceOnTheMainThreadAndOnlyWhileOnline() {
        Plugin plugin = onMainThread();
        Player online = player();
        Player offline = player();
        when(offline.isOnline()).thenReturn(false);
        List<Player> ran = new ArrayList<>();

        MenuNavigator.onMain(plugin, online, () -> ran.add(online));
        MenuNavigator.onMain(plugin, offline, () -> ran.add(offline));

        assertThat(ran).containsExactly(online);
    }

    @Test
    void onMainWaitsForTheNextTickOffTheMainThread() {
        Plugin plugin = onMainThread();
        when(plugin.getServer().isPrimaryThread()).thenReturn(false);
        when(plugin.isEnabled()).thenReturn(true);
        List<String> ran = new ArrayList<>();

        MenuNavigator.onMain(plugin, player(), () -> ran.add("ran"));

        assertThat(ran).isEmpty();
        verify(plugin.getServer().getScheduler()).runTask(eq(plugin), any(Runnable.class));
    }

    @Test
    void aFallbackThatFailsPassesOverScreensThePlayerMayNotSee() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        FakeMenu forbidden = new FakeMenu("Debts");
        MenuNavigator.openRoot(player, results);
        MenuNavigator.open(player, forbidden);
        forbidden.permitted = false;
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<FakeMenu> board = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT, true,
                new Pending<>(board, Opening::screen), STATUS);
        board.completeExceptionally(new IllegalStateException("the database is down"));

        assertThat(forbidden.reopened).isNull();
        assertThat(results.reopened.statusShown).isEqualTo(FAILED);
        verify(player, never()).closeDialog();
    }

    @Test
    void anActionStillRunningPutsTheLoadingScreenInPlaceOfItsScreen() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("List"));
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.act(homeland(), loading, player, confirm, CompletableFuture::new);

        assertThat(loading.shownTo).isSameAs(player);
        assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("List")));
    }

    @Test
    void anActionDecidedAtOncePutsUpNoLoadingScreen() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.act(homeland(), loading, player, confirm, () -> Outcome.done(STATUS).now());

        assertThat(loading.shownTo).isNull();
        assertThat(confirm.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void aResultWhileStillOnTheLoadingScreenLands() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        acting.complete(Outcome.done(STATUS));

        assertThat(confirm.reopened.shownTo).isSameAs(player);
        assertThat(confirm.reopened.statusShown).isEqualTo(STATUS);
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        verify(player, never()).closeDialog();
    }

    @Test
    void aResultWhileStillOnTheLoadingScreenLandsUnderTheConfirmation() {
        Player player = player();
        FakeMenu list = new FakeMenu("List");
        MenuNavigator.openRoot(player, list);
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        acting.complete(Outcome.done(STATUS));

        assertThat(list.reopened.statusShown).isEqualTo(STATUS);
        assertThat(confirm.reopened).isNull();
        assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void anActionsLoadingScreenCannotBeLeftWhileALoadsCan() {
        Player player = player();

        NavigableMenu waiting = MenuNavigator.waitingScreen(homeland(), player);
        NavigableMenu loading = MenuNavigator.loadingScreen(homeland(), player);

        assertThat(waiting).isInstanceOfSatisfying(LoadingScreen.class, screen -> {
            assertThat(screen.leavable()).isFalse();
            assertThat(screen.reopen()).isInstanceOfSatisfying(LoadingScreen.class,
                    again -> assertThat(again.leavable()).isFalse());
        });
        assertThat(loading).isInstanceOfSatisfying(LoadingScreen.class,
                screen -> assertThat(screen.leavable()).isTrue());
        assertThat(waiting.isStandIn()).isTrue();
        assertThat(loading.isStandIn()).isTrue();
    }

    @Test
    void aResultAfterTheWindowWasHiddenStillLands() {
        Player player = player();
        FakeMenu list = new FakeMenu("List");
        MenuNavigator.openRoot(player, list);
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        // The waiting screen's one button hides the window and leaves the trail as it is.
        player.closeDialog();
        acting.complete(Outcome.done(STATUS));

        assertThat(list.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void onTrailPassesOverTheLoadingScreenAnActionWaitsOn() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Case Admin"));
        FakeMenu confirm = new FakeMenu("Delete", true);
        MenuNavigator.open(player, confirm);
        MenuNavigator.act(homeland(), new StandIn("Loading"), player, confirm, CompletableFuture::new);

        assertThat(MenuNavigator.onTrail(player, menu -> !"Case Admin".equals(((FakeMenu) menu).name))).isFalse();
        assertThat(MenuNavigator.onTrail(player, menu -> "Case Admin".equals(((FakeMenu) menu).name))).isTrue();
    }

    @Test
    void aResultAfterTheyOpenedSomethingElseShowsNothingAndIsLogged() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        HomelandSecurity plugin = homeland();
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(plugin, new FakeMenu("Loading"), player, confirm, () -> acting);

        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        acting.complete(Outcome.done(STATUS));

        assertThat(confirm.reopened).isNull();
        assertThat(home.reopened).isNull();
        assertThat(home.statusShown).isNull();
        verify(player, never()).sendMessage(any(Component.class));
        verify(plugin.getComponentLogger()).info(any(Component.class));
    }

    @Test
    void aFailureAfterTheyOpenedSomethingElseShowsNothingEither() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        acting.completeExceptionally(new IllegalStateException("database down"));

        assertThat(confirm.reopened).isNull();
        assertThat(home.statusShown).isNull();
    }

    @Test
    void aResultForAPlayerWhoWentOfflineShowsNothing() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        when(player.isOnline()).thenReturn(false);
        acting.complete(Outcome.done(STATUS));

        assertThat(confirm.reopened).isNull();
    }

    @Test
    void anActionThatPutThePlayerInTheWorldTakesTheLoadingScreenDown() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<@Nullable Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        acting.complete(null);

        assertThat(confirm.reopened).isNull();
        verify(player).closeDialog();
    }

    private @NotNull Player player() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        when(player.getName()).thenReturn("Steve");
        players.add(player);
        return player;
    }

    private static void show(@NotNull NavigableMenu loading, @NotNull Player player,
                             @NotNull MenuNavigator.Placement placement,
                             @NotNull CompletableFuture<? extends NavigableMenu> menu) {
        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, placement,
                new Pending<>(menu, Opening::screen), null);
    }

    /** The plugin, on the main thread, for a call that may open a fallback. */
    private static @NotNull HomelandSecurity homeland() {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        Server server = mock(Server.class);
        when(server.isPrimaryThread()).thenReturn(true);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getComponentLogger()).thenReturn(mock(ComponentLogger.class));
        when(plugin.getDialogStyle()).thenReturn(DialogStyles.style());
        return plugin;
    }

    /** A plugin whose callers are always on the main thread. */
    private static @NotNull Plugin onMainThread() {
        Plugin plugin = mock(Plugin.class);
        Server server = mock(Server.class);
        when(server.isPrimaryThread()).thenReturn(true);
        when(server.getScheduler()).thenReturn(mock(BukkitScheduler.class));
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getComponentLogger()).thenReturn(mock(ComponentLogger.class));
        return plugin;
    }

    /** A screen that records who it was shown to, with which status, and what it reopened as. */
    private static class FakeMenu implements NavigableMenu {

        final String name;
        final boolean confirmation;
        boolean permitted = true;
        @Nullable Player shownTo;
        @Nullable StatusLine statusShown;
        @Nullable FakeMenu reopened;

        FakeMenu(String name) {
            this(name, false);
        }

        FakeMenu(String name, boolean confirmation) {
            this.name = name;
            this.confirmation = confirmation;
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            reopened = new FakeMenu(name, confirmation);
            reopened.permitted = permitted;
            return reopened;
        }

        @Override
        public @NotNull Component subject() {
            return Component.text(name);
        }

        @Override
        public boolean isConfirmation() {
            return confirmation;
        }

        @Override
        public boolean permitted(@NotNull Player player) {
            return permitted;
        }

        @Override
        public void showTo(@NotNull Player player, @Nullable StatusLine status) {
            shownTo = player;
            statusShown = status;
        }

        /** Not called: {@link #showTo} is overridden, and a Paper dialog needs a running server. */
        @Override
        public @NotNull Dialog render(@Nullable StatusLine status) {
            throw new UnsupportedOperationException();
        }
    }

    private static @NotNull NavigableMenu.Reload reload(@NotNull NavigableMenu loading,
                                                        @NotNull CompletableFuture<? extends NavigableMenu> load) {
        return new NavigableMenu.Reload(onMainThread(), loading, () -> FAILED, new Pending<>(load, Opening::screen));
    }

    /** A screen that reads its contents again when it is shown again, each copy with the same load. */
    private static final class ReloadingMenu extends FakeMenu {

        private final NavigableMenu.Reload reload;

        ReloadingMenu(String name, NavigableMenu.Reload reload) {
            super(name);
            this.reload = reload;
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            reopened = new ReloadingMenu(name, reload);
            return reopened;
        }

        @Override
        public @NotNull NavigableMenu.Reload reload(@NotNull Player player) {
            return reload;
        }
    }

    /** The loading screen's stand-in, as {@link LoadingScreen} is one. */
    private static final class StandIn extends FakeMenu {

        StandIn(String name) {
            super(name);
        }

        @Override
        public boolean isStandIn() {
            return true;
        }
    }

    private static final class BoardMenu extends FakeMenu {

        BoardMenu(String name) {
            super(name);
        }
    }
}
