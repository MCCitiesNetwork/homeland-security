package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileActions.Action;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileActions.Target;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import org.assertj.core.api.Assertions;


/**
 * Which staff actions the player file shows, for which permissions and which player.
 */
class PlayerFileActionsTest {

    private static final String WANTED_CREATE = "homelandsecurity.wanted.create";
    private static final String OFFICER = "homelandsecurity.officer";
    private static final String ADMIN_TOOLS = "homelandsecurity.admin.tools";
    private static final String ADMIN_JAIL = "homelandsecurity.admin.jail";

    private static final Set<String> EVERYTHING = Set.of(WANTED_CREATE, OFFICER, ADMIN_TOOLS, ADMIN_JAIL);

    /** Online, wanted, owing and free: everything but the sentence actions applies. */
    private static final Target WANTED_ONLINE = new Target(false, true, false, false, true, true);

    /** Online and serving a sentence, owing nothing. */
    private static final Target SERVING = new Target(false, true, true, false, false, false);

    @Test
    @DisplayName("a viewer with every permission sees each action that applies, in order")
    void everything() {
        Assertions.assertThat(PlayerFileActions.shown(EVERYTHING::contains, WANTED_ONLINE))
                .containsExactly(Action.FILE_CHARGES, Action.SEND_TO_JAIL, Action.TRACK, Action.CLEAR_WANTED_POINTS, Action.FORGIVE_ALL);
        Assertions.assertThat(PlayerFileActions.shown(EVERYTHING::contains, SERVING))
                .containsExactly(Action.FILE_CHARGES, Action.TRACK, Action.ADJUST_SENTENCE, Action.RELEASE);
    }

    @Test
    @DisplayName("a viewer with no staff permission sees no action")
    void nobody() {
        Assertions.assertThat(PlayerFileActions.shown(_ -> false, WANTED_ONLINE)).isEmpty();
    }

    @Test
    @DisplayName("wanted.create alone gives File Charges")
    void wantedCreate() {
        Assertions.assertThat(PlayerFileActions.shown(WANTED_CREATE::equals, WANTED_ONLINE)).containsExactly(Action.FILE_CHARGES);
    }

    @Test
    @DisplayName("officer alone gives Track")
    void officer() {
        Assertions.assertThat(PlayerFileActions.shown(OFFICER::equals, WANTED_ONLINE)).containsExactly(Action.TRACK);
    }

    @Test
    @DisplayName("admin.tools alone gives Clear Wanted Points and Forgive All, not the jail actions")
    void adminToolsAlone() {
        Assertions.assertThat(PlayerFileActions.shown(ADMIN_TOOLS::equals, WANTED_ONLINE))
                .containsExactly(Action.CLEAR_WANTED_POINTS, Action.FORGIVE_ALL);
        Assertions.assertThat(PlayerFileActions.shown(ADMIN_TOOLS::equals, SERVING)).isEmpty();
    }

    @Test
    @DisplayName("admin.jail without admin.tools gives nothing, as the commands need both")
    void adminJailAlone() {
        Assertions.assertThat(PlayerFileActions.shown(ADMIN_JAIL::equals, WANTED_ONLINE)).isEmpty();
        Assertions.assertThat(PlayerFileActions.shown(ADMIN_JAIL::equals, SERVING)).isEmpty();
    }

    @Test
    @DisplayName("admin.tools with admin.jail gives the jail actions")
    void adminJail() {
        Set<String> jailStaff = Set.of(ADMIN_TOOLS, ADMIN_JAIL);
        Assertions.assertThat(PlayerFileActions.shown(jailStaff::contains, SERVING)).containsExactly(Action.ADJUST_SENTENCE, Action.RELEASE);
        Assertions.assertThat(PlayerFileActions.shown(jailStaff::contains, WANTED_ONLINE))
                .containsExactly(Action.SEND_TO_JAIL, Action.CLEAR_WANTED_POINTS, Action.FORGIVE_ALL);
    }

    @Test
    @DisplayName("Send to Jail needs the player online, and a running sentence only when they escaped")
    void sendToJail() {
        Assertions.assertThat(PlayerFileActions.applies(Action.SEND_TO_JAIL, new Target(false, false, false, false, true, false))).isFalse();
        Assertions.assertThat(PlayerFileActions.applies(Action.SEND_TO_JAIL, new Target(false, true, true, false, true, false))).isFalse();
        Assertions.assertThat(PlayerFileActions.applies(Action.SEND_TO_JAIL, new Target(false, true, true, true, true, false))).isTrue();
        Assertions.assertThat(PlayerFileActions.applies(Action.SEND_TO_JAIL, new Target(false, true, false, false, false, false))).isTrue();
    }

    @Test
    @DisplayName("Track needs the player online, and is never on the viewer's own file")
    void track() {
        Assertions.assertThat(PlayerFileActions.applies(Action.TRACK, new Target(false, false, false, false, true, false))).isFalse();
        Assertions.assertThat(PlayerFileActions.applies(Action.TRACK, new Target(true, true, false, false, true, false))).isFalse();
        Assertions.assertThat(PlayerFileActions.applies(Action.TRACK, new Target(false, true, false, false, false, false))).isTrue();
    }

    @Test
    @DisplayName("Clear Wanted Points needs wanted points, and Forgive All needs unpaid fines")
    void clearAndForgive() {
        Target clean = new Target(false, true, false, false, false, false);
        Assertions.assertThat(PlayerFileActions.applies(Action.CLEAR_WANTED_POINTS, clean)).isFalse();
        Assertions.assertThat(PlayerFileActions.applies(Action.FORGIVE_ALL, clean)).isFalse();
    }

    @Test
    @DisplayName("Adjust Sentence and Release need a sentence with time left, online or not")
    void sentenceActions() {
        Target offlineServing = new Target(false, false, true, false, false, false);
        Target free = new Target(false, true, false, false, true, true);
        for (Action action : new Action[] {Action.ADJUST_SENTENCE, Action.RELEASE}) {
            Assertions.assertThat(PlayerFileActions.applies(action, offlineServing)).isTrue();
            Assertions.assertThat(PlayerFileActions.applies(action, free)).isFalse();
        }
    }
}
