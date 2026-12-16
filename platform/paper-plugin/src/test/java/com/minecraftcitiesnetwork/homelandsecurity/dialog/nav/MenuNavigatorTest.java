package com.minecraftcitiesnetwork.homelandsecurity.dialog.nav;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import net.kyori.adventure.text.Component;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;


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

        Assertions.assertThat(board.statusShown).isEqualTo(STATUS);

        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.back(player);

        Assertions.assertThat(board.reopened.statusShown).isEqualTo(StatusLine.none());
        Assertions.assertThat(board.reopened.shownTo).isSameAs(player);
    }

    @Test
    void replaceWithAStatusShowsItWithoutDeepeningTheTrail() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        MenuNavigator.open(player, new FakeMenu("Form"));
        FakeMenu refused = new FakeMenu("Form");

        MenuNavigator.replace(player, refused, STATUS);

        Assertions.assertThat(refused.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Board")));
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

        Assertions.assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(caseScreen.reopened.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Board")));
    }

    @Test
    void completeDropsEveryConfirmationOnTop() {
        Player player = player();
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Void", true));
        MenuNavigator.open(player, new FakeMenu("Are you sure", true));

        MenuNavigator.complete(player, STATUS);

        Assertions.assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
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

        Assertions.assertThat(board.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(caseScreen.reopened).isNull();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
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

        Assertions.assertThat(upperBoard.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(lowerBoard.reopened).isNull();
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lower board")));
    }

    @Test
    void completeOntoAMatchNotOnTheTrailShowsTheScreenUnderTheConfirmation() {
        Player player = player();
        FakeMenu caseScreen = new FakeMenu("Case");
        MenuNavigator.openRoot(player, caseScreen);
        MenuNavigator.open(player, new FakeMenu("Claim", true));

        MenuNavigator.completeOnto(player, STATUS, BoardMenu.class::isInstance);

        Assertions.assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void completeOntoWithAFallbackOpensItAsRootWhenTheTargetIsNotOnTheTrail() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Case"));
        MenuNavigator.open(player, new FakeMenu("Solve", true));
        FakeMenu standIn = new BoardMenu("Board");

        MenuNavigator.completeOnto(homeland(), player, STATUS, BoardMenu.class::isInstance,
                MenuNavigator.Placement.ROOT, () -> Pending.now(standIn));

        Assertions.assertThat(standIn.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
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

        Assertions.assertThat(board.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(standIn.shownTo).isNull();
    }

    @Test
    void completeClosesWhenNothingIsLeft() {
        Player player = player();
        FakeMenu claim = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, claim);

        MenuNavigator.complete(player, STATUS);

        Mockito.verify(player).closeDialog();
        Assertions.assertThat(claim.reopened).isNull();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void completeClosesWithNoTrail() {
        Player player = player();

        MenuNavigator.complete(player, STATUS);

        Mockito.verify(player).closeDialog();
    }

    @Test
    void backWithAParentGoesBackWhenThereIsAScreenUnder() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        MenuNavigator.openRoot(player, board);
        MenuNavigator.open(player, new FakeMenu("History"));
        FakeMenu parent = new FakeMenu("Record");

        MenuNavigator.back(player, () -> parent);

        Assertions.assertThat(board.reopened.shownTo).isSameAs(player);
        Assertions.assertThat(parent.shownTo).isNull();
    }

    @Test
    void backWithAParentOpensItWhenNothingIsUnder() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("History"));
        FakeMenu parent = new FakeMenu("Record");

        MenuNavigator.back(player, () -> parent);

        Assertions.assertThat(parent.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void backLabelNamesThePreviousSubject() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        MenuNavigator.open(player, new FakeMenu("Case"));
        MenuNavigator.open(player, new FakeMenu("Clues"));

        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Case")));
    }

    @Test
    void backLabelSaysCloseOnARoot() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));

        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void backLabelSaysCloseWithNoTrail() {
        Assertions.assertThat(MenuNavigator.backLabel(player(), CLOSE, BACK)).isEqualTo(CLOSE);
    }

    @Test
    void completeOntoWithNoStatusShowsTheMatchRebuiltWithNone() {
        Player player = player();
        FakeMenu file = new FakeMenu("File");
        MenuNavigator.openRoot(player, file);
        MenuNavigator.open(player, new FakeMenu("Debts"));
        MenuNavigator.open(player, new FakeMenu("Debt"));

        MenuNavigator.completeOnto(homeland(), player, StatusLine.none(), menu -> menu == file, MenuNavigator.Placement.ON_TOP,
                () -> Pending.now(new FakeMenu("New")));

        Assertions.assertThat(file.reopened.shownTo).isSameAs(player);
        Assertions.assertThat(file.reopened.statusShown).isEqualTo(StatusLine.none());
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void completeOntoWithAFallbackOnTopOpensItOverTheScreenLeft() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Debts"));
        MenuNavigator.open(player, new FakeMenu("Debt"));
        FakeMenu file = new FakeMenu("File");

        MenuNavigator.completeOnto(homeland(), player, StatusLine.none(), _ -> false, MenuNavigator.Placement.ON_TOP,
                () -> Pending.now(file));

        Assertions.assertThat(file.shownTo).isSameAs(player);
        Assertions.assertThat(file.statusShown).isEqualTo(StatusLine.none());
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Debt")));
    }

    @Test
    void showOpensALoadedScreenAtOnceWithNoLoadingScreen() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu wanted = new FakeMenu("Wanted");

        show(loading, player, MenuNavigator.Placement.ROOT, CompletableFuture.completedFuture(wanted));

        Assertions.assertThat(wanted.shownTo).isSameAs(player);
        Assertions.assertThat(loading.shownTo).isNull();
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
        Assertions.assertThat(loading.shownTo).isSameAs(player);

        load.complete(wanted);

        Assertions.assertThat(wanted.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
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
                }), StatusLine.none());
        Assertions.assertThat(built).isEmpty();

        load.complete("Board");

        Assertions.assertThat(built).singleElement().satisfies(menu -> {
            Assertions.assertThat(menu.shownTo).isSameAs(player);
            Assertions.assertThat(menu.statusShown).isEqualTo(STATUS);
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
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Debts, page 1")));

        load.complete(pageTwo);

        Assertions.assertThat(pageTwo.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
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

        Assertions.assertThat(pageOne.reopened.statusShown).isEqualTo(FAILED);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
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

        Assertions.assertThat(wanted.shownTo).isNull();
        Assertions.assertThat(home.reopened.shownTo).isSameAs(player);
    }

    @Test
    void aFailedLoadShowsTheScreenUnderTheLoadingScreenWithARedLine() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        CompletableFuture<FakeMenu> load = new CompletableFuture<>();

        show(new FakeMenu("Loading"), player, MenuNavigator.Placement.ON_TOP, load);
        load.completeExceptionally(new IllegalStateException("database down"));

        Assertions.assertThat(home.reopened.statusShown).isEqualTo(FAILED);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aFailedLoadWithNothingUnderShowsTheRedLineOnTheLoadingScreen() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");

        show(loading, player, MenuNavigator.Placement.ROOT,
                CompletableFuture.failedFuture(new IllegalStateException("database down")));

        Assertions.assertThat(loading.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aBuildThatOpensNothingIsAFailure() {
        Player player = player();
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT,
                new Pending<>(CompletableFuture.completedFuture("Board"), _ -> null), StatusLine.none());

        Assertions.assertThat(loading.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aBuildThatThrowsIsAFailure() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ON_TOP, new Pending<>(CompletableFuture.completedFuture("Board"), _ -> {
                    throw new IllegalStateException("bug");
                }), StatusLine.none());

        Assertions.assertThat(home.reopened.statusShown).isEqualTo(FAILED);
    }

    @Test
    void aRefusalOfALoadedScreenShowsOnTheScreenItWasAskedFrom() {
        Player player = player();
        FakeMenu debts = new FakeMenu("My Debts");
        MenuNavigator.openRoot(player, debts);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(CompletableFuture.completedFuture(0L), _ -> Opening.refused(STATUS)), StatusLine.none());

        Assertions.assertThat(debts.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(loading.shownTo).isNull();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefusalAfterLoadingShowsOnTheScreenUnderTheLoadingScreen() {
        Player player = player();
        FakeMenu status = new FakeMenu("My Status");
        MenuNavigator.openRoot(player, status);
        CompletableFuture<Long> load = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ON_TOP, new Pending<>(load, _ -> Opening.refused(STATUS)), StatusLine.none());
        load.complete(0L);

        Assertions.assertThat(status.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefusedRootShowsTheLineOnTheLoadingScreen() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Something else"));
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT,
                new Pending<>(CompletableFuture.completedFuture(0L), _ -> Opening.refused(STATUS)), StatusLine.none());

        Assertions.assertThat(loading.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void refuseShowsTheLineOnTheScreenItWasAskedFromWithoutLoadingAnything() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.refuse(homeland(), player, MenuNavigator.Placement.ON_TOP, STATUS);

        Assertions.assertThat(home.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void notReadyShowsTheStylesNotReadyLine() {
        Player player = player();
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);

        MenuNavigator.notReady(homeland(), player, MenuNavigator.Placement.ON_TOP);

        Assertions.assertThat(home.reopened.statusShown.kind()).isEqualTo(StatusLine.Kind.ERROR);
        Assertions.assertThat(home.reopened.statusShown.text()).isEqualTo(DialogStyles.style().notReadyStatus());
    }

    @Test
    void aFallbackStatusGoesOnAScreenThatCarriesNone() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");

        MenuNavigator.show(onMainThread(), new FakeMenu("Loading"), () -> FAILED, player,
                MenuNavigator.Placement.ROOT, Pending.now(board), STATUS);

        Assertions.assertThat(board.statusShown).isEqualTo(STATUS);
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
                new Pending<>(name, _ -> Opening.then(new Pending<>(file, Opening::screen))), StatusLine.none());

        name.complete("Steve");

        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lookup")));
        FakeMenu steve = new FakeMenu("Steve");
        file.complete(steve);

        Assertions.assertThat(steve.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Lookup")));
    }

    @Test
    void aLoadThatLeadsToAnotherAlreadyInOpensItAtOnce() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Lookup"));
        FakeMenu loading = new FakeMenu("Loading");
        FakeMenu steve = new FakeMenu("Steve");

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(CompletableFuture.completedFuture("Steve"), _ -> Opening.then(Pending.now(steve))), StatusLine.none());

        Assertions.assertThat(loading.shownTo).isNull();
        Assertions.assertThat(steve.shownTo).isSameAs(player);
    }

    @Test
    void aScreenThePlayerMayNotSeeIsNotOpenedAndTheDialogCloses() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Board"));
        FakeMenu forbidden = new FakeMenu("Debts");
        forbidden.permitted = false;

        MenuNavigator.open(player, forbidden);

        Assertions.assertThat(forbidden.shownTo).isNull();
        Mockito.verify(player).closeDialog();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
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

        Assertions.assertThat(forbiddenRoot.shownTo).isNull();
        Assertions.assertThat(forbiddenView.shownTo).isNull();
        Mockito.verify(player, Mockito.times(2)).closeDialog();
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

        Assertions.assertThat(forbidden.shownTo).isNull();
        Mockito.verify(player).closeDialog();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void backToAScreenThePlayerMayNoLongerSeeClosesTheDialog() {
        Player player = player();
        FakeMenu list = new FakeMenu("Voided");
        MenuNavigator.openRoot(player, list);
        MenuNavigator.open(player, new FakeMenu("Void"));
        list.permitted = false;

        MenuNavigator.back(player);

        Assertions.assertThat(list.reopened).isNotNull();
        Assertions.assertThat(list.reopened.shownTo).isNull();
        Mockito.verify(player).closeDialog();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aRefreshOrAnActionEndingOnAScreenThePlayerMayNoLongerSeeClosesTheDialog() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");
        MenuNavigator.openRoot(player, board);
        board.permitted = false;

        MenuNavigator.refresh(player);

        Assertions.assertThat(board.reopened).isNotNull();
        Assertions.assertThat(board.reopened.shownTo).isNull();

        FakeMenu admin = new FakeMenu("Admin");
        MenuNavigator.openRoot(player, admin);
        MenuNavigator.open(player, new FakeMenu("Confirm", true));
        admin.permitted = false;

        MenuNavigator.complete(player, STATUS);

        // Passed over without being rebuilt: the landing asks the gate first.
        Assertions.assertThat(admin.reopened).isNull();
        Mockito.verify(player, Mockito.times(2)).closeDialog();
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

        Assertions.assertThat(results.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Mockito.verify(player, Mockito.never()).closeDialog();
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

        Assertions.assertThat(caseScreen.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(board.reopened).isNull();
        Mockito.verify(player, Mockito.never()).closeDialog();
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

        Assertions.assertThat(board.shownTo).isNull();
        Assertions.assertThat(caseAdmin.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Case")));
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void aLoadTurnedAwayAsNotPermittedTakesTheLoadingScreenOffAndCloses() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Home"));
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<Long> load = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ON_TOP,
                new Pending<>(load, _ -> Opening.notPermitted()), StatusLine.none());
        load.complete(0L);

        Mockito.verify(player).closeDialog();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void aFallbackTurnedAwayAsNotPermittedLandsOnTheTrail() {
        Player player = player();
        FakeMenu results = new FakeMenu("Results");
        MenuNavigator.openRoot(player, results);
        FakeMenu loading = new FakeMenu("Loading");
        CompletableFuture<Long> load = new CompletableFuture<>();

        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, MenuNavigator.Placement.ROOT, true,
                new Pending<>(load, _ -> Opening.notPermitted()), STATUS);
        load.complete(0L);

        Assertions.assertThat(results.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Mockito.verify(player, Mockito.never()).closeDialog();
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

        Assertions.assertThat(loading.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Results")));

        FakeMenu forbidden = new BoardMenu("Board");
        forbidden.permitted = false;
        board.complete(forbidden);

        Assertions.assertThat(forbidden.shownTo).isNull();
        Assertions.assertThat(results.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Mockito.verify(player, Mockito.never()).closeDialog();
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

        Assertions.assertThat(loaded.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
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

        Assertions.assertThat(results.reopened.statusShown).isEqualTo(FAILED);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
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
        Assertions.assertThat(loading.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));

        FakeMenu fresh = new FakeMenu("Board");
        load.complete(fresh);

        Assertions.assertThat(fresh.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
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

        Assertions.assertThat(fresh.shownTo).isNull();
        Assertions.assertThat(home.reopened.shownTo).isSameAs(player);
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

        Assertions.assertThat(board.reopened.statusShown).isEqualTo(FAILED);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("Home")));
    }

    @Test
    void anActionEndingOnAScreenThatReloadsKeepsItsStatusOnWhatTheLoadBuilds() {
        Player player = player();
        FakeMenu fresh = new FakeMenu("Board");
        MenuNavigator.openRoot(player, new ReloadingMenu("Board",
                reload(new FakeMenu("Loading"), CompletableFuture.completedFuture(fresh))));
        MenuNavigator.open(player, new FakeMenu("Claim", true));

        MenuNavigator.complete(player, STATUS);

        Assertions.assertThat(fresh.statusShown).isEqualTo(STATUS);
    }

    @Test
    void onMainRunsAtOnceOnTheMainThreadAndOnlyWhileOnline() {
        Plugin plugin = onMainThread();
        Player online = player();
        Player offline = player();
        Mockito.when(offline.isOnline()).thenReturn(false);
        List<Player> ran = new ArrayList<>();

        MenuNavigator.onMain(plugin, online, () -> ran.add(online));
        MenuNavigator.onMain(plugin, offline, () -> ran.add(offline));

        Assertions.assertThat(ran).containsExactly(online);
    }

    @Test
    void onMainWaitsForTheNextTickOffTheMainThread() {
        Plugin plugin = onMainThread();
        Mockito.when(plugin.getServer().isPrimaryThread()).thenReturn(false);
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        List<String> ran = new ArrayList<>();

        MenuNavigator.onMain(plugin, player(), () -> ran.add("ran"));

        Assertions.assertThat(ran).isEmpty();
        Mockito.verify(plugin.getServer().getScheduler()).runTask(ArgumentMatchers.eq(plugin), ArgumentMatchers.any(Runnable.class));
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

        Assertions.assertThat(forbidden.reopened).isNull();
        Assertions.assertThat(results.reopened.statusShown).isEqualTo(FAILED);
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void anActionStillRunningPutsTheLoadingScreenInPlaceOfItsScreen() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("List"));
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.act(homeland(), loading, player, confirm, CompletableFuture::new);

        Assertions.assertThat(loading.shownTo).isSameAs(player);
        Assertions.assertThat(MenuNavigator.backLabel(player, CLOSE, BACK)).isEqualTo(BACK.append(Component.text("List")));
    }

    @Test
    void anActionDecidedAtOncePutsUpNoLoadingScreen() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        FakeMenu loading = new FakeMenu("Loading");

        MenuNavigator.act(homeland(), loading, player, confirm, () -> Outcome.done(STATUS).now());

        Assertions.assertThat(loading.shownTo).isNull();
        Assertions.assertThat(confirm.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void aResultWhileStillOnTheLoadingScreenLands() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        acting.complete(Outcome.done(STATUS));

        Assertions.assertThat(confirm.reopened.shownTo).isSameAs(player);
        Assertions.assertThat(confirm.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void aResultWhileStillOnTheLoadingScreenLandsUnderTheConfirmation() {
        Player player = player();
        FakeMenu list = new FakeMenu("List");
        MenuNavigator.openRoot(player, list);
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        acting.complete(Outcome.done(STATUS));

        Assertions.assertThat(list.reopened.statusShown).isEqualTo(STATUS);
        Assertions.assertThat(confirm.reopened).isNull();
        Assertions.assertThat(MenuNavigator.hasPrevious(player)).isFalse();
    }

    @Test
    void anActionsLoadingScreenCannotBeLeftWhileALoadsCan() {
        Player player = player();

        NavigableMenu waiting = MenuNavigator.waitingScreen(homeland(), player);
        NavigableMenu loading = MenuNavigator.loadingScreen(homeland(), player);

        Assertions.assertThat(waiting).isInstanceOfSatisfying(LoadingScreen.class, screen -> {
            Assertions.assertThat(screen.leavable()).isFalse();
            Assertions.assertThat(screen.reopen()).isInstanceOfSatisfying(LoadingScreen.class,
                    again -> Assertions.assertThat(again.leavable()).isFalse());
        });
        Assertions.assertThat(loading).isInstanceOfSatisfying(LoadingScreen.class,
                screen -> Assertions.assertThat(screen.leavable()).isTrue());
        Assertions.assertThat(waiting.isStandIn()).isTrue();
        Assertions.assertThat(loading.isStandIn()).isTrue();
    }

    @Test
    void aResultAfterTheWindowWasHiddenStillLands() {
        Player player = player();
        FakeMenu list = new FakeMenu("List");
        MenuNavigator.openRoot(player, list);
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.open(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        // The waiting screen's one button hides the window and leaves the trail as it is.
        player.closeDialog();
        acting.complete(Outcome.done(STATUS));

        Assertions.assertThat(list.reopened.statusShown).isEqualTo(STATUS);
    }

    @Test
    void onTrailPassesOverTheLoadingScreenAnActionWaitsOn() {
        Player player = player();
        MenuNavigator.openRoot(player, new FakeMenu("Case Admin"));
        FakeMenu confirm = new FakeMenu("Delete", true);
        MenuNavigator.open(player, confirm);
        MenuNavigator.act(homeland(), new StandIn("Loading"), player, confirm, CompletableFuture::new);

        Assertions.assertThat(MenuNavigator.onTrail(player, menu -> !"Case Admin".equals(((FakeMenu) menu).name))).isFalse();
        Assertions.assertThat(MenuNavigator.onTrail(player, menu -> "Case Admin".equals(((FakeMenu) menu).name))).isTrue();
    }

    @Test
    void aResultAfterTheyOpenedSomethingElseShowsNothingAndIsLogged() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        Loggers.Recorded recorded = Loggers.recording();
        HomelandSecurity plugin = homeland(recorded.logger());
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(plugin, new FakeMenu("Loading"), player, confirm, () -> acting);

        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        acting.complete(Outcome.done(STATUS));

        Assertions.assertThat(confirm.reopened).isNull();
        Assertions.assertThat(home.reopened).isNull();
        Assertions.assertThat(home.statusShown).isEqualTo(StatusLine.none());
        Mockito.verify(player, Mockito.never()).sendMessage(ArgumentMatchers.any(Component.class));
        Assertions.assertThat(recorded.messages(Level.INFO)).hasSize(1);
    }

    @Test
    void aFailureAfterTheyOpenedSomethingElseShowsNothingEither() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        acting.completeExceptionally(new IllegalStateException("database down"));

        Assertions.assertThat(confirm.reopened).isNull();
        Assertions.assertThat(home.statusShown).isEqualTo(StatusLine.none());
    }

    @Test
    void aResultForAPlayerWhoWentOfflineShowsNothing() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        Mockito.when(player.isOnline()).thenReturn(false);
        acting.complete(Outcome.done(STATUS));

        Assertions.assertThat(confirm.reopened).isNull();
    }

    @Test
    void anActionThatPutThePlayerInTheWorldTakesTheLoadingScreenDown() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        Loggers.Recorded log = Loggers.recording();
        HomelandSecurity plugin = homeland(log.logger());
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        FakeMenu loading = new FakeMenu("Loading");
        MenuNavigator.act(plugin, loading, player, confirm, () -> acting);

        acting.complete(Outcome.inWorld());

        Assertions.assertThat(confirm.reopened).isNull();
        Mockito.verify(player).closeDialog();
        Assertions.assertThat(log.messages(Level.INFO)).isEmpty();
    }

    @Test
    void anActionThatPutThePlayerInTheWorldAtOnceShowsAndClosesNothing() {
        Player player = player();
        FakeMenu list = new FakeMenu("List");
        MenuNavigator.openRoot(player, list);
        Loggers.Recorded log = Loggers.recording();
        HomelandSecurity plugin = homeland(log.logger());

        MenuNavigator.act(plugin, new FakeMenu("Loading"), player, list, () -> Outcome.inWorld().now());

        Assertions.assertThat(list.reopened).isNull();
        Mockito.verify(player, Mockito.never()).closeDialog();
        Assertions.assertThat(log.messages(Level.INFO)).isEmpty();
    }

    @Test
    void anActionThatPutThePlayerInTheWorldAfterTheyMovedOnShowsNothingAndLogsNothing() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        Loggers.Recorded log = Loggers.recording();
        HomelandSecurity plugin = homeland(log.logger());
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(plugin, new FakeMenu("Loading"), player, confirm, () -> acting);
        FakeMenu home = new FakeMenu("Home");
        MenuNavigator.openRoot(player, home);
        home.statusShown = null;

        acting.complete(Outcome.inWorld());

        Assertions.assertThat(confirm.reopened).isNull();
        Assertions.assertThat(home.reopened).isNull();
        Assertions.assertThat(home.statusShown).as("nothing is shown again").isNull();
        Mockito.verify(player, Mockito.never()).closeDialog();
        Assertions.assertThat(log.messages(Level.INFO)).isEmpty();
    }

    @Test
    void anActionThatPutThePlayerInTheWorldAfterTheyWentOfflineShowsNothing() {
        Player player = player();
        FakeMenu confirm = new FakeMenu("Claim", true);
        MenuNavigator.openRoot(player, confirm);
        CompletableFuture<Outcome> acting = new CompletableFuture<>();
        MenuNavigator.act(homeland(), new FakeMenu("Loading"), player, confirm, () -> acting);

        Mockito.when(player.isOnline()).thenReturn(false);
        acting.complete(Outcome.inWorld());

        Assertions.assertThat(confirm.reopened).isNull();
        Mockito.verify(player, Mockito.never()).closeDialog();
    }

    @Test
    void aScreenOpenedWithNoStatusLineIsShownWithNone() {
        Player player = player();
        FakeMenu board = new FakeMenu("Board");

        MenuNavigator.openRoot(player, board);

        Assertions.assertThat(board.shownTo).isSameAs(player);
        Assertions.assertThat(board.statusShown).isEqualTo(StatusLine.none());
        Assertions.assertThat(((Opening.Screen) Opening.screen(board)).status()).isEqualTo(StatusLine.none());
    }

    private @NotNull Player player() {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(player.getName()).thenReturn("Steve");
        players.add(player);
        return player;
    }

    private static void show(@NotNull NavigableMenu loading, @NotNull Player player,
                             @NotNull MenuNavigator.Placement placement,
                             @NotNull CompletableFuture<? extends NavigableMenu> menu) {
        MenuNavigator.show(onMainThread(), loading, () -> FAILED, player, placement,
                new Pending<>(menu, Opening::screen), StatusLine.none());
    }

    /** The plugin, on the main thread, for a call that may open a fallback. */
    private static @NotNull HomelandSecurity homeland() {
        return homeland(Loggers.quiet("MenuNavigatorTest"));
    }

    private static @NotNull HomelandSecurity homeland(@NotNull Logger logger) {
        HomelandSecurity plugin = Plugins.mock();
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.isPrimaryThread()).thenReturn(true);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.getLogger()).thenReturn(logger);
        Mockito.when(plugin.dialogStyle()).thenReturn(DialogStyles.style());
        return plugin;
    }

    /** A plugin whose callers are always on the main thread. */
    private static @NotNull Plugin onMainThread() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.isPrimaryThread()).thenReturn(true);
        Mockito.when(server.getScheduler()).thenReturn(Mockito.mock(BukkitScheduler.class));
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(plugin.getLogger()).thenReturn(Loggers.quiet("MenuNavigatorTest"));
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
        public void showTo(@NotNull Player player, @NotNull StatusLine status) {
            shownTo = player;
            statusShown = status;
        }

        /** Not called: {@link #showTo} is overridden, and a Paper dialog needs a running server. */
        @Override
        public @NotNull Dialog render(@NotNull StatusLine status) {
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
        public @NotNull Optional<NavigableMenu.Reload> reload(@NotNull Player player) {
            return Optional.of(reload);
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
