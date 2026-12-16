package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

/**
 * A row of the Emergency Calls list opens the claim screen only for somebody who can claim. A
 * viewer given {@code emergency.view} alone reads the list, and a row that opened a screen with no
 * Claim button would be a dead end.
 */
class EmergencyCallsMenuTest {

    private static final EmergencyCall CALL = new EmergencyCall(UUID.nameUUIDFromBytes("report".getBytes()),
            UUID.nameUUIDFromBytes("case".getBytes()), UUID.nameUUIDFromBytes("reporter".getBytes()),
            "world", 101, 64, -202, 1_700_000_000_000L);

    private static EmergencyCallsMenu menuFor(Player viewer) {
        EmergencyHost host = Mockito.mock(EmergencyHost.class);
        Mockito.when(host.dialogStyle()).thenReturn(DialogStyles.style());
        Mockito.when(host.emergencyCallsMenuConfig()).thenReturn(new EmergencyCallsMenuSettings(
                "CALLS", "Open", "%count% open", "None", "%reporter% at %world%", "unknown"));
        return new EmergencyCallsMenu(host, viewer, Mockito.mock(InvestigationManager.class), List.of(), ListView.FIRST);
    }

    private static ListRow rowFor(Player viewer) {
        EmergencyCallsMenu menu = menuFor(viewer);
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            // The row names its reporter, which asks the server for the player.
            Player reporter = Mockito.mock(Player.class);
            Mockito.when(reporter.getName()).thenReturn("Morgan");
            bukkit.when(() -> Bukkit.getPlayer(CALL.reporterId())).thenReturn(reporter);
            return menu.row(CALL);
        }
    }

    private static Player holding(HomelandSecurityPermission... held) {
        Player player = Mockito.mock(Player.class);
        for (HomelandSecurityPermission permission : held) {
            Mockito.when(player.hasPermission(permission.toString())).thenReturn(true);
        }
        return player;
    }

    @Test
    void aDetectiveGetsARowThatOpensTheClaimScreen() {
        Assertions.assertThat(rowFor(holding(HomelandSecurityPermission.DETECTIVE)).click()).isPresent();
    }

    @Test
    void eitherNodeOpensTheListAndNoNodeDoesNot() {
        Player detective = holding(HomelandSecurityPermission.DETECTIVE);
        Player viewer = holding(HomelandSecurityPermission.EMERGENCY_REPORT_VIEW);
        Player nobody = holding();
        Assertions.assertThat(menuFor(detective).permitted(detective)).isTrue();
        Assertions.assertThat(menuFor(viewer).permitted(viewer)).isTrue();
        Assertions.assertThat(menuFor(nobody).permitted(nobody)).isFalse();
    }

    @Test
    void somebodyWithOnlyEmergencyViewGetsAPlainTextRow() {
        Assertions.assertThat(rowFor(holding(HomelandSecurityPermission.EMERGENCY_REPORT_VIEW)).click()).isEmpty();
    }
}
