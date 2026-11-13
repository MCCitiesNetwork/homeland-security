package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home;

import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.ADMIN;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.CASE_BOARD;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.DUEL;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.EMERGENCY_CALLS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.LOOK_UP;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.MOST_WANTED;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.MY_DEBTS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.MY_STATUS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.OUTSTANDING_DEBTS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.SETTINGS;
import static net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.home.HomeEntry.VOIDED;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which buttons Home shows for which permissions, and in what order.
 */
class HomeEntryTest {

    private static final Set<String> PLAYER = Set.of(
            "homelandsecurity.record.criminal.self",
            "homelandsecurity.debt",
            "homelandsecurity.duel");

    private static final Set<String> DETECTIVE = union(PLAYER, Set.of(
            "homelandsecurity.investigation.list",
            "homelandsecurity.detective"));

    private static final Set<String> OFFICER = union(DETECTIVE, Set.of(
            "homelandsecurity.wanted.view"));

    private static final Set<String> STAFF = union(OFFICER, Set.of(
            "homelandsecurity.record.criminal.other",
            "homelandsecurity.debt.others",
            "homelandsecurity.void.review"));

    private static final Set<String> ADMINISTRATOR = union(STAFF, Set.of(
            "homelandsecurity.admin.tools"));

    @Test
    @DisplayName("a plain player sees My Status, My Debts, Duel and Settings")
    void plainPlayer() {
        assertThat(HomeEntry.allowed(PLAYER::contains)).containsExactly(MY_STATUS, MY_DEBTS, DUEL, SETTINGS);
    }

    @Test
    @DisplayName("a detective also sees the case board and emergency calls")
    void detective() {
        assertThat(HomeEntry.allowed(DETECTIVE::contains))
                .containsExactly(MY_STATUS, MY_DEBTS, CASE_BOARD, EMERGENCY_CALLS, DUEL, SETTINGS);
    }

    @Test
    @DisplayName("an officer also sees Most Wanted")
    void officer() {
        assertThat(HomeEntry.allowed(OFFICER::contains))
                .containsExactly(MY_STATUS, MY_DEBTS, CASE_BOARD, EMERGENCY_CALLS, MOST_WANTED, DUEL, SETTINGS);
    }

    @Test
    @DisplayName("staff also see Look Up a Player, Outstanding Debts and Voided")
    void staff() {
        assertThat(HomeEntry.allowed(STAFF::contains)).containsExactly(
                MY_STATUS, MY_DEBTS, CASE_BOARD, EMERGENCY_CALLS, MOST_WANTED,
                LOOK_UP, OUTSTANDING_DEBTS, VOIDED, DUEL, SETTINGS);
    }

    @Test
    @DisplayName("an administrator also sees Admin Tools, last")
    void administrator() {
        assertThat(HomeEntry.allowed(ADMINISTRATOR::contains)).containsExactly(
                MY_STATUS, MY_DEBTS, CASE_BOARD, EMERGENCY_CALLS, MOST_WANTED,
                LOOK_UP, OUTSTANDING_DEBTS, VOIDED, DUEL, SETTINGS, ADMIN);
    }

    @Test
    @DisplayName("a viewer with no permissions sees only Settings")
    void nobody() {
        assertThat(HomeEntry.allowed(_ -> false)).containsExactly(SETTINGS);
    }

    @Test
    @DisplayName("each entry with permissions shows for any one of them alone")
    void eachEntryAlone() {
        for (HomeEntry entry : HomeEntry.values()) {
            for (HomelandSecurityPermission permission : entry.permissions()) {
                String node = permission.getPermission();
                assertThat(HomeEntry.allowed(node::equals)).contains(entry, SETTINGS);
            }
        }
    }

    @Test
    @DisplayName("the case board shows for a detective without the list node, and for the list node alone")
    void caseBoardEitherNode() {
        assertThat(HomeEntry.allowed("homelandsecurity.detective"::equals))
                .containsExactly(CASE_BOARD, EMERGENCY_CALLS, SETTINGS);
        assertThat(HomeEntry.allowed("homelandsecurity.investigation.list"::equals))
                .containsExactly(CASE_BOARD, SETTINGS);
    }

    private static Set<String> union(Set<String> first, Set<String> second) {
        Set<String> all = new HashSet<>(first);
        all.addAll(second);
        return Set.copyOf(all);
    }
}
