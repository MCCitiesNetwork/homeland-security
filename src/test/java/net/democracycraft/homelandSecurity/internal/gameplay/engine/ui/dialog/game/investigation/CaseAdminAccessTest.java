package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which Case Admin controls a viewer gets: the admin node and a live case for any of them, the
 * status node for the status, and a ready eraser for the delete.
 */
class CaseAdminAccessTest {

    @Test
    @DisplayName("everything with both nodes, a live case and a ready eraser")
    void everythingWhenAllowed() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, true, true);
        assertThat(access.mayOpen()).isTrue();
        assertThat(access.maySetStatus()).isTrue();
        assertThat(access.mayManageDetectives()).isTrue();
        assertThat(access.mayDelete()).isTrue();
    }

    @Test
    @DisplayName("nothing without the admin node, whatever else holds")
    void nothingWithoutAdminTools() {
        CaseAdminAccess access = new CaseAdminAccess(false, true, true, true);
        assertThat(access.mayOpen()).isFalse();
        assertThat(access.maySetStatus()).isFalse();
        assertThat(access.mayManageDetectives()).isFalse();
        assertThat(access.mayDelete()).isFalse();
    }

    @Test
    @DisplayName("nothing on a case opened read-only, voided, deleted or replaced")
    void nothingOnACaseOutOfPlay() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, false, true);
        assertThat(access.mayOpen()).isFalse();
        assertThat(access.maySetStatus()).isFalse();
        assertThat(access.mayManageDetectives()).isFalse();
        assertThat(access.mayDelete()).isFalse();
    }

    @Test
    @DisplayName("no status without the status node, as the command refuses it")
    void noStatusWithoutTheStatusNode() {
        CaseAdminAccess access = new CaseAdminAccess(true, false, true, true);
        assertThat(access.mayOpen()).isTrue();
        assertThat(access.maySetStatus()).isFalse();
        assertThat(access.mayManageDetectives()).isTrue();
        assertThat(access.mayDelete()).isTrue();
    }

    @Test
    @DisplayName("clues and progress need the admin node and a live case, and nothing else")
    void cluesAndProgress() {
        assertThat(new CaseAdminAccess(true, false, true, false).mayHandOutClues()).isTrue();
        assertThat(new CaseAdminAccess(true, false, true, false).maySetProgress()).isTrue();
        assertThat(new CaseAdminAccess(false, true, true, true).mayHandOutClues()).isFalse();
        assertThat(new CaseAdminAccess(false, true, true, true).maySetProgress()).isFalse();
        assertThat(new CaseAdminAccess(true, true, false, true).mayHandOutClues()).isFalse();
        assertThat(new CaseAdminAccess(true, true, false, true).maySetProgress()).isFalse();
    }

    @Test
    @DisplayName("no delete until the record eraser is ready")
    void noDeleteBeforeTheEraser() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, true, false);
        assertThat(access.mayOpen()).isTrue();
        assertThat(access.mayDelete()).isFalse();
    }
}
