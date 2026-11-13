package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardRows.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.CaseBoardRows.Viewer;
import org.bukkit.permissions.Permissible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What a row on the case board opens, for viewers with active.all, with override, and with neither,
 * each a detective, for a viewer with only the board's list permission, and for a viewer outside the
 * board's gate.
 */
class CaseBoardRowsTest {

    private static final Viewer ACTIVE_ALL = new Viewer(true, true, false, true);
    private static final Viewer OVERRIDE = new Viewer(true, false, true, true);
    private static final Viewer NEITHER = new Viewer(true, false, false, true);
    private static final Viewer LIST_ONLY = new Viewer(false, false, false, true);
    private static final Viewer OUTSIDE_THE_BOARD = new Viewer(false, true, true, false);

    @Test
    @DisplayName("another detective's case opens read-only with active.all")
    void othersOpenReadOnlyWithActiveAll() {
        assertThat(CaseBoardRows.mayOpen(ACTIVE_ALL, CaseSection.OTHERS)).isEqualTo(Opening.READ_ONLY);
    }

    @Test
    @DisplayName("another detective's case can be changed only with override")
    void othersOpenToChangeWithOverride() {
        assertThat(CaseBoardRows.mayOpen(OVERRIDE, CaseSection.OTHERS)).isEqualTo(Opening.CHANGE);
        assertThat(CaseBoardRows.mayOpen(new Viewer(true, true, true, true), CaseSection.OTHERS)).isEqualTo(Opening.CHANGE);
    }

    @Test
    @DisplayName("another detective's case opens nothing with neither permission")
    void othersOpenNothingWithNeither() {
        assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.OTHERS)).isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("an unclaimed case asks a detective to claim, whatever else they hold")
    void unclaimedAsksADetectiveToClaim() {
        assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
        assertThat(CaseBoardRows.mayOpen(ACTIVE_ALL, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
        assertThat(CaseBoardRows.mayOpen(OVERRIDE, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
    }

    @Test
    @DisplayName("an unclaimed case opens read-only for somebody who is not a detective")
    void unclaimedOpensReadOnlyForANonDetective() {
        assertThat(CaseBoardRows.mayOpen(LIST_ONLY, CaseSection.UNCLAIMED)).isEqualTo(Opening.READ_ONLY);
        assertThat(CaseBoardRows.mayOpen(new Viewer(false, true, true, true), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.READ_ONLY);
    }

    @Test
    @DisplayName("an unclaimed case opens nothing for somebody outside the board's gate, whatever else they hold")
    void unclaimedOpensNothingOutsideTheBoard() {
        assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD, CaseSection.UNCLAIMED)).isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("a staff screen's gate lets somebody outside the board read an unclaimed case")
    void aStaffGateReadsAnUnclaimedCase() {
        assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD.readingToo(true), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.READ_ONLY);
        assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD.readingToo(false), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("a player reads unclaimed cases exactly when they pass the board's gate")
    void theBoardsGateIsTheReader() {
        assertThat(Viewer.of(holding("homelandsecurity.investigation.list")).reader()).isTrue();
        assertThat(Viewer.of(holding("homelandsecurity.detective")).reader()).isTrue();
        assertThat(Viewer.of(holding("homelandsecurity.investigation.active.all")).reader()).isFalse();
        assertThat(Viewer.of(holding()).reader()).isFalse();
    }

    @Test
    @DisplayName("your own cases and closed cases open as they are, with neither permission")
    void ownAndClosedOpenToChange() {
        assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.YOURS)).isEqualTo(Opening.CHANGE);
        assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.CLOSED)).isEqualTo(Opening.CHANGE);
    }

    private static Permissible holding(String... nodes) {
        Permissible permissible = mock(Permissible.class);
        for (String node : nodes) {
            when(permissible.hasPermission(node)).thenReturn(true);
        }
        return permissible;
    }
}
