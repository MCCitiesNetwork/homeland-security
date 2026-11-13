package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Target;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.ADJUST_SENTENCE;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.CLEAR_WANTED_POINTS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.FILE_CHARGES;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.FORGIVE_ALL;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.RELEASE;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.SEND_TO_JAIL;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.PlayerFileActions.Action.TRACK;
import static org.assertj.core.api.Assertions.assertThat;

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
        assertThat(PlayerFileActions.shown(EVERYTHING::contains, WANTED_ONLINE))
                .containsExactly(FILE_CHARGES, SEND_TO_JAIL, TRACK, CLEAR_WANTED_POINTS, FORGIVE_ALL);
        assertThat(PlayerFileActions.shown(EVERYTHING::contains, SERVING))
                .containsExactly(FILE_CHARGES, TRACK, ADJUST_SENTENCE, RELEASE);
    }

    @Test
    @DisplayName("a viewer with no staff permission sees no action")
    void nobody() {
        assertThat(PlayerFileActions.shown(_ -> false, WANTED_ONLINE)).isEmpty();
    }

    @Test
    @DisplayName("wanted.create alone gives File Charges")
    void wantedCreate() {
        assertThat(PlayerFileActions.shown(WANTED_CREATE::equals, WANTED_ONLINE)).containsExactly(FILE_CHARGES);
    }

    @Test
    @DisplayName("officer alone gives Track")
    void officer() {
        assertThat(PlayerFileActions.shown(OFFICER::equals, WANTED_ONLINE)).containsExactly(TRACK);
    }

    @Test
    @DisplayName("admin.tools alone gives Clear Wanted Points and Forgive All, not the jail actions")
    void adminToolsAlone() {
        assertThat(PlayerFileActions.shown(ADMIN_TOOLS::equals, WANTED_ONLINE))
                .containsExactly(CLEAR_WANTED_POINTS, FORGIVE_ALL);
        assertThat(PlayerFileActions.shown(ADMIN_TOOLS::equals, SERVING)).isEmpty();
    }

    @Test
    @DisplayName("admin.jail without admin.tools gives nothing, as the commands need both")
    void adminJailAlone() {
        assertThat(PlayerFileActions.shown(ADMIN_JAIL::equals, WANTED_ONLINE)).isEmpty();
        assertThat(PlayerFileActions.shown(ADMIN_JAIL::equals, SERVING)).isEmpty();
    }

    @Test
    @DisplayName("admin.tools with admin.jail gives the jail actions")
    void adminJail() {
        Set<String> jailStaff = Set.of(ADMIN_TOOLS, ADMIN_JAIL);
        assertThat(PlayerFileActions.shown(jailStaff::contains, SERVING)).containsExactly(ADJUST_SENTENCE, RELEASE);
        assertThat(PlayerFileActions.shown(jailStaff::contains, WANTED_ONLINE))
                .containsExactly(SEND_TO_JAIL, CLEAR_WANTED_POINTS, FORGIVE_ALL);
    }

    @Test
    @DisplayName("Send to Jail needs the player online, and a running sentence only when they escaped")
    void sendToJail() {
        assertThat(PlayerFileActions.applies(SEND_TO_JAIL, new Target(false, false, false, false, true, false))).isFalse();
        assertThat(PlayerFileActions.applies(SEND_TO_JAIL, new Target(false, true, true, false, true, false))).isFalse();
        assertThat(PlayerFileActions.applies(SEND_TO_JAIL, new Target(false, true, true, true, true, false))).isTrue();
        assertThat(PlayerFileActions.applies(SEND_TO_JAIL, new Target(false, true, false, false, false, false))).isTrue();
    }

    @Test
    @DisplayName("Track needs the player online, and is never on the viewer's own file")
    void track() {
        assertThat(PlayerFileActions.applies(TRACK, new Target(false, false, false, false, true, false))).isFalse();
        assertThat(PlayerFileActions.applies(TRACK, new Target(true, true, false, false, true, false))).isFalse();
        assertThat(PlayerFileActions.applies(TRACK, new Target(false, true, false, false, false, false))).isTrue();
    }

    @Test
    @DisplayName("Clear Wanted Points needs wanted points, and Forgive All needs unpaid fines")
    void clearAndForgive() {
        Target clean = new Target(false, true, false, false, false, false);
        assertThat(PlayerFileActions.applies(CLEAR_WANTED_POINTS, clean)).isFalse();
        assertThat(PlayerFileActions.applies(FORGIVE_ALL, clean)).isFalse();
    }

    @Test
    @DisplayName("Adjust Sentence and Release need a sentence with time left, online or not")
    void sentenceActions() {
        Target offlineServing = new Target(false, false, true, false, false, false);
        Target free = new Target(false, true, false, false, true, true);
        for (Action action : new Action[] {ADJUST_SENTENCE, RELEASE}) {
            assertThat(PlayerFileActions.applies(action, offlineServing)).isTrue();
            assertThat(PlayerFileActions.applies(action, free)).isFalse();
        }
    }
}
