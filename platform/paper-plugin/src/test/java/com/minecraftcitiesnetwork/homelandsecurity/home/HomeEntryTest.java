package com.minecraftcitiesnetwork.homelandsecurity.home;

import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import org.assertj.core.api.Assertions;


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
        Assertions.assertThat(HomeEntry.allowed(PLAYER::contains)).containsExactly(HomeEntry.MY_STATUS, HomeEntry.MY_DEBTS, HomeEntry.DUEL, HomeEntry.SETTINGS);
    }

    @Test
    @DisplayName("a detective also sees the case board and emergency calls")
    void detective() {
        Assertions.assertThat(HomeEntry.allowed(DETECTIVE::contains))
                .containsExactly(HomeEntry.MY_STATUS, HomeEntry.MY_DEBTS, HomeEntry.CASE_BOARD, HomeEntry.EMERGENCY_CALLS, HomeEntry.DUEL, HomeEntry.SETTINGS);
    }

    @Test
    @DisplayName("an officer also sees Most Wanted")
    void officer() {
        Assertions.assertThat(HomeEntry.allowed(OFFICER::contains))
                .containsExactly(HomeEntry.MY_STATUS, HomeEntry.MY_DEBTS, HomeEntry.CASE_BOARD, HomeEntry.EMERGENCY_CALLS, HomeEntry.MOST_WANTED,
                        HomeEntry.DUEL, HomeEntry.SETTINGS);
    }

    @Test
    @DisplayName("staff also see Look Up a Player, Outstanding Debts and Voided")
    void staff() {
        Assertions.assertThat(HomeEntry.allowed(STAFF::contains)).containsExactly(
                HomeEntry.MY_STATUS, HomeEntry.MY_DEBTS, HomeEntry.CASE_BOARD, HomeEntry.EMERGENCY_CALLS, HomeEntry.MOST_WANTED,
                HomeEntry.LOOK_UP, HomeEntry.OUTSTANDING_DEBTS, HomeEntry.VOIDED, HomeEntry.DUEL, HomeEntry.SETTINGS);
    }

    @Test
    @DisplayName("an administrator also sees Admin Tools, last")
    void administrator() {
        Assertions.assertThat(HomeEntry.allowed(ADMINISTRATOR::contains)).containsExactly(
                HomeEntry.MY_STATUS, HomeEntry.MY_DEBTS, HomeEntry.CASE_BOARD, HomeEntry.EMERGENCY_CALLS, HomeEntry.MOST_WANTED,
                HomeEntry.LOOK_UP, HomeEntry.OUTSTANDING_DEBTS, HomeEntry.VOIDED, HomeEntry.DUEL, HomeEntry.SETTINGS, HomeEntry.ADMIN);
    }

    @Test
    @DisplayName("a viewer with no permissions sees only Settings")
    void nobody() {
        Assertions.assertThat(HomeEntry.allowed(_ -> false)).containsExactly(HomeEntry.SETTINGS);
    }

    @Test
    @DisplayName("each entry with permissions shows for any one of them alone")
    void eachEntryAlone() {
        for (HomeEntry entry : HomeEntry.values()) {
            showsForEachPermissionAlone(entry);
        }
    }

    private static void showsForEachPermissionAlone(HomeEntry entry) {
        for (HomelandSecurityPermission permission : entry.permissions()) {
            String node = permission.permission();
            Assertions.assertThat(HomeEntry.allowed(node::equals)).contains(entry, HomeEntry.SETTINGS);
        }
    }

    @Test
    @DisplayName("the case board shows for a detective without the list node, and for the list node alone")
    void caseBoardEitherNode() {
        Assertions.assertThat(HomeEntry.allowed("homelandsecurity.detective"::equals))
                .containsExactly(HomeEntry.CASE_BOARD, HomeEntry.EMERGENCY_CALLS, HomeEntry.SETTINGS);
        Assertions.assertThat(HomeEntry.allowed("homelandsecurity.investigation.list"::equals))
                .containsExactly(HomeEntry.CASE_BOARD, HomeEntry.SETTINGS);
    }

    private static Set<String> union(Set<String> first, Set<String> second) {
        Set<String> all = new HashSet<>(first);
        all.addAll(second);
        return Set.copyOf(all);
    }
}
