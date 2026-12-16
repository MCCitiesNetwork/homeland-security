package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardRows.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseBoardRows.Viewer;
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
        Assertions.assertThat(CaseBoardRows.mayOpen(ACTIVE_ALL, CaseSection.OTHERS)).isEqualTo(Opening.READ_ONLY);
    }

    @Test
    @DisplayName("another detective's case can be changed only with override")
    void othersOpenToChangeWithOverride() {
        Assertions.assertThat(CaseBoardRows.mayOpen(OVERRIDE, CaseSection.OTHERS)).isEqualTo(Opening.CHANGE);
        Assertions.assertThat(CaseBoardRows.mayOpen(new Viewer(true, true, true, true), CaseSection.OTHERS)).isEqualTo(Opening.CHANGE);
    }

    @Test
    @DisplayName("another detective's case opens nothing with neither permission")
    void othersOpenNothingWithNeither() {
        Assertions.assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.OTHERS)).isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("an unclaimed case asks a detective to claim, whatever else they hold")
    void unclaimedAsksADetectiveToClaim() {
        Assertions.assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
        Assertions.assertThat(CaseBoardRows.mayOpen(ACTIVE_ALL, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
        Assertions.assertThat(CaseBoardRows.mayOpen(OVERRIDE, CaseSection.UNCLAIMED)).isEqualTo(Opening.CLAIM);
    }

    @Test
    @DisplayName("an unclaimed case opens read-only for somebody who is not a detective")
    void unclaimedOpensReadOnlyForANonDetective() {
        Assertions.assertThat(CaseBoardRows.mayOpen(LIST_ONLY, CaseSection.UNCLAIMED)).isEqualTo(Opening.READ_ONLY);
        Assertions.assertThat(CaseBoardRows.mayOpen(new Viewer(false, true, true, true), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.READ_ONLY);
    }

    @Test
    @DisplayName("an unclaimed case opens nothing for somebody outside the board's gate, whatever else they hold")
    void unclaimedOpensNothingOutsideTheBoard() {
        Assertions.assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD, CaseSection.UNCLAIMED)).isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("a staff screen's gate lets somebody outside the board read an unclaimed case")
    void aStaffGateReadsAnUnclaimedCase() {
        Assertions.assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD.readingToo(true), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.READ_ONLY);
        Assertions.assertThat(CaseBoardRows.mayOpen(OUTSIDE_THE_BOARD.readingToo(false), CaseSection.UNCLAIMED))
                .isEqualTo(Opening.NONE);
    }

    @Test
    @DisplayName("a player reads unclaimed cases exactly when they pass the board's gate")
    void theBoardsGateIsTheReader() {
        Assertions.assertThat(Viewer.of(holding("homelandsecurity.investigation.list")).reader()).isTrue();
        Assertions.assertThat(Viewer.of(holding("homelandsecurity.detective")).reader()).isTrue();
        Assertions.assertThat(Viewer.of(holding("homelandsecurity.investigation.active.all")).reader()).isFalse();
        Assertions.assertThat(Viewer.of(holding()).reader()).isFalse();
    }

    @Test
    @DisplayName("your own cases and closed cases open as they are, with neither permission")
    void ownAndClosedOpenToChange() {
        Assertions.assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.YOURS)).isEqualTo(Opening.CHANGE);
        Assertions.assertThat(CaseBoardRows.mayOpen(NEITHER, CaseSection.CLOSED)).isEqualTo(Opening.CHANGE);
    }

    private static Permissible holding(String... nodes) {
        Permissible permissible = Mockito.mock(Permissible.class);
        for (String node : nodes) {
            Mockito.when(permissible.hasPermission(node)).thenReturn(true);
        }
        return permissible;
    }
}
