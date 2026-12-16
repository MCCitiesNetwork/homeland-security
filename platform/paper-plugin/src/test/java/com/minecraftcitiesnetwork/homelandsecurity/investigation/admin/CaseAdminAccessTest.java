package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * Which Case Admin controls a viewer gets: the admin node and a live case for any of them, the
 * status node for the status, and a ready eraser for the delete.
 */
class CaseAdminAccessTest {

    @Test
    @DisplayName("everything with both nodes, a live case and a ready eraser")
    void everythingWhenAllowed() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, true, true);
        Assertions.assertThat(access.mayOpen()).isTrue();
        Assertions.assertThat(access.maySetStatus()).isTrue();
        Assertions.assertThat(access.mayManageDetectives()).isTrue();
        Assertions.assertThat(access.mayDelete()).isTrue();
    }

    @Test
    @DisplayName("nothing without the admin node, whatever else holds")
    void nothingWithoutAdminTools() {
        CaseAdminAccess access = new CaseAdminAccess(false, true, true, true);
        Assertions.assertThat(access.mayOpen()).isFalse();
        Assertions.assertThat(access.maySetStatus()).isFalse();
        Assertions.assertThat(access.mayManageDetectives()).isFalse();
        Assertions.assertThat(access.mayDelete()).isFalse();
    }

    @Test
    @DisplayName("nothing on a case opened read-only, voided, deleted or replaced")
    void nothingOnACaseOutOfPlay() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, false, true);
        Assertions.assertThat(access.mayOpen()).isFalse();
        Assertions.assertThat(access.maySetStatus()).isFalse();
        Assertions.assertThat(access.mayManageDetectives()).isFalse();
        Assertions.assertThat(access.mayDelete()).isFalse();
    }

    @Test
    @DisplayName("no status without the status node, as the command refuses it")
    void noStatusWithoutTheStatusNode() {
        CaseAdminAccess access = new CaseAdminAccess(true, false, true, true);
        Assertions.assertThat(access.mayOpen()).isTrue();
        Assertions.assertThat(access.maySetStatus()).isFalse();
        Assertions.assertThat(access.mayManageDetectives()).isTrue();
        Assertions.assertThat(access.mayDelete()).isTrue();
    }

    @Test
    @DisplayName("clues and progress need the admin node and a live case, and nothing else")
    void cluesAndProgress() {
        Assertions.assertThat(new CaseAdminAccess(true, false, true, false).mayHandOutClues()).isTrue();
        Assertions.assertThat(new CaseAdminAccess(true, false, true, false).maySetProgress()).isTrue();
        Assertions.assertThat(new CaseAdminAccess(false, true, true, true).mayHandOutClues()).isFalse();
        Assertions.assertThat(new CaseAdminAccess(false, true, true, true).maySetProgress()).isFalse();
        Assertions.assertThat(new CaseAdminAccess(true, true, false, true).mayHandOutClues()).isFalse();
        Assertions.assertThat(new CaseAdminAccess(true, true, false, true).maySetProgress()).isFalse();
    }

    @Test
    @DisplayName("no delete until the record eraser is ready")
    void noDeleteBeforeTheEraser() {
        CaseAdminAccess access = new CaseAdminAccess(true, true, true, false);
        Assertions.assertThat(access.mayOpen()).isTrue();
        Assertions.assertThat(access.mayDelete()).isFalse();
    }
}
