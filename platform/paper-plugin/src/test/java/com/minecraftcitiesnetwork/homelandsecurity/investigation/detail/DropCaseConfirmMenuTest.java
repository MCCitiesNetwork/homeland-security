package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import com.minecraftcitiesnetwork.homelandsecurity.notification.DetectiveNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import io.papermc.paper.dialog.DialogResponseView;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Dropping hands the case back for every detective on it, so the confirmation says how many lose it
 * and each of them is told a reason that names nobody.
 */
class DropCaseConfirmMenuTest {

    private static final String REASON = "the case was handed back to the reports queue";

    private final UUID caseId = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final InvestigationLifecycleService lifecycle = Mockito.mock(InvestigationLifecycleService.class);
    private final HomelandSecurity plugin = Plugins.mock();
    private final InvestigationMenuConfigProvider provider = Mockito.mock(InvestigationMenuConfigProvider.class);

    DropCaseConfirmMenuTest() {
        DropCaseConfirmMenuSettings settings = new DropCaseConfirmMenuSettings("CASE", "Drop case",
                "Drop? Every detective on it loses it (%detective_count% now).", "Drop case",
                "You dropped it.", "No longer.");
        Mockito.when(provider.dropCaseConfirmMenuConfig()).thenReturn(settings);
        DetectiveNotificationSettings notifications = Mockito.mock(DetectiveNotificationSettings.class);
        Mockito.when(notifications.droppedReason()).thenReturn(REASON);
        Mockito.when(plugin.detectiveNotificationConfig()).thenReturn(notifications);
        InvestigationManagerImp manager = Mockito.mock(InvestigationManagerImp.class);
        Mockito.when(manager.getInvestigation(caseId)).thenReturn(Optional.of(investigation));
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(caseId);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);
        Mockito.when(investigation.detectives()).thenReturn(List.of(Mockito.mock(PoliceRole.class), Mockito.mock(PoliceRole.class)));
        Mockito.when(plugin.investigationMenuConfigProvider()).thenReturn(provider);
        Mockito.when(plugin.investigationManager()).thenReturn(manager);
        Mockito.when(plugin.investigationLifecycleService()).thenReturn(lifecycle);
        Mockito.when(plugin.dialogStyle()).thenReturn(DialogStyles.style());
    }

    @Test
    void theBodySaysHowManyDetectivesLoseTheCase() {
        DropCaseConfirmMenu menu = new DropCaseConfirmMenu(plugin, investigation, Map.of());

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(menu.infoLine()))
                .isEqualTo("Drop? Every detective on it loses it (2 now).");
    }

    @Test
    void everyDetectiveIsGivenTheDroppedReasonFromTheNotificationSettings() {
        Player detective = Mockito.mock(Player.class);
        Mockito.when(detective.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(true);
        DropCaseConfirmMenu menu = new DropCaseConfirmMenu(plugin, investigation, Map.of());

        menu.act(detective, Mockito.mock(DialogResponseView.class));

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        Mockito.verify(lifecycle).releaseToReported(Mockito.eq(investigation), reason.capture());
        Assertions.assertThat(reason.getValue()).isEqualTo(REASON);
    }

    @Test
    void theCaseIsShownAsDropped() {
        Player detective = Mockito.mock(Player.class);
        Mockito.when(detective.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(true);
        DropCaseConfirmMenu menu = new DropCaseConfirmMenu(plugin, investigation, Map.of());

        ConfirmScreen.Outcome outcome = menu.act(detective, Mockito.mock(DialogResponseView.class)).join();

        Assertions.assertThat(outcome.status().kind()).isEqualTo(StatusLine.Kind.SUCCESS);
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(outcome.status().text())).isEqualTo("You dropped it.");
    }

    @Test
    void aCaseTakenAwayWhileTheScreenSatOpenIsNotReleased() {
        Player detective = Mockito.mock(Player.class);
        Mockito.when(detective.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(false);
        MurderInvestigationMenuSettings caseScreen = Mockito.mock(MurderInvestigationMenuSettings.class);
        Mockito.when(caseScreen.staleStatusMiniMessage()).thenReturn("That case changed.");
        Mockito.when(provider.murderInvestigationDetailMenuConfig()).thenReturn(caseScreen);
        DropCaseConfirmMenu menu = new DropCaseConfirmMenu(plugin, investigation, Map.of());

        ConfirmScreen.Outcome outcome = menu.act(detective, Mockito.mock(DialogResponseView.class)).join();

        Mockito.verify(lifecycle, Mockito.never()).releaseToReported(Mockito.any(), Mockito.any());
        Assertions.assertThat(outcome.status().kind()).isEqualTo(StatusLine.Kind.ERROR);
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(outcome.status().text())).isEqualTo("That case changed.");
    }
}
