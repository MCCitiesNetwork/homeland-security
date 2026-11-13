package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Where deleting, solving or dropping a case lands: never on a screen of the case the player is done with. */
class LeaveCaseLandingTest {

    private static final StatusLine DELETED = StatusLine.ok(Component.text("Case deleted."));
    private static final StatusLine SOLVED = StatusLine.ok(Component.text("Case solved."));
    private static final UUID CASE_ID = new UUID(0x1234_5678_9abcL, 0x0fed_cba9_8765L);

    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    private final List<Player> players = new ArrayList<>();

    @AfterEach
    void forgetPlayers() {
        players.forEach(MenuNavigator::forget);
    }

    @Test
    void anAdminWithoutTheBoardWhoDeletesFromAdminSearchLandsOnTheResults() {
        Player admin = player();
        Screen results = new Screen("Search results");
        Screen caseAdmin = new OfCase("Case Admin", false);
        MenuNavigator.openRoot(admin, results);
        MenuNavigator.open(admin, new OfCase("Case", false));
        MenuNavigator.open(admin, caseAdmin);
        MenuNavigator.open(admin, new OfCase("Delete", true));

        land(admin, CaseScreens.afterLeaving(admin, plugin, CASE_ID, DELETED));

        assertThat(results.reopened.statusShown).isEqualTo(DELETED);
        assertThat(caseAdmin.reopened).isNull();
        assertThat(MenuNavigator.hasPrevious(admin)).isFalse();
        verify(admin, never()).closeDialog();
    }

    @Test
    void theBoardOnTheTrailIsLandedOnBeforeAListAboveIt() {
        Player detective = player(HomelandSecurityPermission.DETECTIVE);
        Screen board = new BoardScreen("Board");
        Screen section = new Screen("Your cases");
        MenuNavigator.openRoot(detective, board);
        MenuNavigator.open(detective, section);
        MenuNavigator.open(detective, new OfCase("Case", false));
        MenuNavigator.open(detective, new OfCase("Case Admin", false));
        MenuNavigator.open(detective, new OfCase("Delete", true));

        land(detective, CaseScreens.afterLeaving(detective, plugin, CASE_ID, DELETED));

        assertThat(board.reopened.statusShown).isEqualTo(DELETED);
        assertThat(section.reopened).isNull();
    }

    @Test
    void aSummaryOfTheDeletedCaseIsPassedOverAsWell() {
        Player admin = player();
        Screen file = new Screen("Player file cases");
        MenuNavigator.openRoot(admin, file);
        MenuNavigator.open(admin, new OfCase("Record summary", false));
        MenuNavigator.open(admin, new OfCase("Case", false));
        MenuNavigator.open(admin, new OfCase("Case Admin", false));
        MenuNavigator.open(admin, new OfCase("Delete", true));

        land(admin, CaseScreens.afterLeaving(admin, plugin, CASE_ID, DELETED));

        assertThat(file.reopened.statusShown).isEqualTo(DELETED);
    }

    @Test
    void aDetectiveWhoSolvesACaseReachedFromPlayerFileCasesLandsBackOnThatList() {
        Player detective = player(HomelandSecurityPermission.DETECTIVE);
        Screen file = new Screen("Player file cases");
        Screen caseScreen = new OfCase("Case", false);
        MenuNavigator.openRoot(detective, file);
        MenuNavigator.open(detective, caseScreen);

        CaseScreens.leaveCase(detective, plugin, CASE_ID, SOLVED);

        assertThat(file.reopened.statusShown).isEqualTo(SOLVED);
        assertThat(caseScreen.reopened).isNull();
        verify(detective, never()).closeDialog();
    }

    @Test
    void aDetectiveWhoDropsACaseFromTheBoardLandsOnTheBoard() {
        Player detective = player(HomelandSecurityPermission.DETECTIVE);
        Screen board = new BoardScreen("Board");
        Screen section = new Screen("Your cases");
        MenuNavigator.openRoot(detective, board);
        MenuNavigator.open(detective, section);
        MenuNavigator.open(detective, new OfCase("Case", false));

        CaseScreens.leaveCase(detective, plugin, CASE_ID, SOLVED);

        assertThat(board.reopened.statusShown).isEqualTo(SOLVED);
        assertThat(section.reopened).isNull();
    }

    @Test
    void withOnlyScreensOfTheCaseABoardHolderGetsAFreshBoardAndNobodyElseLoadsOne() {
        Player admin = player();
        Player detective = player(HomelandSecurityPermission.DETECTIVE);
        for (Player player : List.of(admin, detective)) {
            MenuNavigator.openRoot(player, new OfCase("Case", false));
            MenuNavigator.open(player, new OfCase("Case Admin", false));
            MenuNavigator.open(player, new OfCase("Delete", true));
        }

        assertThat(CaseScreens.afterLeaving(admin, plugin, CASE_ID, DELETED).ifAbsent()).isNull();
        assertThat(CaseScreens.afterLeaving(detective, plugin, CASE_ID, DELETED).ifAbsent()).isNotNull();
    }

    @Test
    void whileTheDeleteWaitsOnItsLoadingScreenTheLandingStillPassesOverTheCase() {
        // Case Admin opened by command, then Delete, then the loading screen the deletion waits on:
        // the trail as it is when the deletion finishes and asks where to land.
        Player admin = player();
        Player boardHolder = player(HomelandSecurityPermission.INVESTIGATION_LIST);
        for (Player player : List.of(admin, boardHolder)) {
            MenuNavigator.openRoot(player, new OfCase("Case Admin", false));
            MenuNavigator.open(player, new OfCase("Delete", true));
            MenuNavigator.replace(player, new Loading());
        }

        Outcome forBoardHolder = CaseScreens.afterLeaving(boardHolder, plugin, CASE_ID, DELETED);
        Outcome forAdmin = CaseScreens.afterLeaving(admin, plugin, CASE_ID, DELETED);

        // A fresh board for whoever may see one; Case Admin of the deleted case never matches.
        assertThat(forBoardHolder.ifAbsent()).isNotNull();
        assertThat(forBoardHolder.match().test(new OfCase("Case Admin", false))).isFalse();
        assertThat(forAdmin.ifAbsent()).isNull();
        assertThat(forAdmin.match().test(new OfCase("Case Admin", false))).isFalse();
    }

    @Test
    void whileTheDeleteWaitsOnItsLoadingScreenAScreenUnderItIsStillLandedOn() {
        Player admin = player();
        Screen results = new Screen("Search results");
        MenuNavigator.openRoot(admin, results);
        MenuNavigator.open(admin, new OfCase("Case Admin", false));
        MenuNavigator.open(admin, new OfCase("Delete", true));
        MenuNavigator.replace(admin, new Loading());

        Outcome landing = CaseScreens.afterLeaving(admin, plugin, CASE_ID, DELETED);
        MenuNavigator.replace(admin, new OfCase("Delete", true)); // put back, as the end of act does
        land(admin, landing);

        assertThat(results.reopened.statusShown).isEqualTo(DELETED);
    }

    /** Lands {@code outcome} the way {@code MenuNavigator.act} does for one with no fallback. */
    private static void land(@NotNull Player player, @NotNull Outcome outcome) {
        assertThat(outcome.ifAbsent()).isNull();
        MenuNavigator.completeOnto(player, outcome.status(), outcome.match());
    }

    private @NotNull Player player(@NotNull HomelandSecurityPermission... held) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.isOnline()).thenReturn(true);
        for (HomelandSecurityPermission permission : held) {
            when(player.hasPermission(permission.getPermission())).thenReturn(true);
        }
        players.add(player);
        return player;
    }

    /** A screen that records what it was shown with and what it reopened as. */
    private static class Screen implements NavigableMenu {

        final String name;
        final boolean confirmation;
        @Nullable StatusLine statusShown;
        @Nullable Screen reopened;

        Screen(String name) {
            this(name, false);
        }

        Screen(String name, boolean confirmation) {
            this.name = name;
            this.confirmation = confirmation;
        }

        Screen copy() {
            return new Screen(name, confirmation);
        }

        @Override
        public @NotNull NavigableMenu reopen() {
            reopened = copy();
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
        public void showTo(@NotNull Player player, @Nullable StatusLine status) {
            statusShown = status;
        }

        /** Not called: {@link #showTo} is overridden, and a Paper dialog needs a running server. */
        @Override
        public @NotNull Dialog render(@Nullable StatusLine status) {
            throw new UnsupportedOperationException();
        }
    }

    /** A screen about the deleted case. */
    private static final class OfCase extends Screen implements SingleCaseScreen {

        OfCase(String name, boolean confirmation) {
            super(name, confirmation);
        }

        @Override
        Screen copy() {
            return new OfCase(name, confirmation);
        }

        @Override
        public @NotNull UUID caseId() {
            return CASE_ID;
        }
    }

    /** The loading screen an action waits on, standing in for its confirmation. */
    private static final class Loading extends Screen {

        Loading() {
            super("Loading");
        }

        @Override
        Screen copy() {
            return new Loading();
        }

        @Override
        public boolean isStandIn() {
            return true;
        }
    }

    private static final class BoardScreen extends Screen implements CaseBoardScreen {

        BoardScreen(String name) {
            super(name);
        }

        @Override
        Screen copy() {
            return new BoardScreen(name);
        }
    }
}
