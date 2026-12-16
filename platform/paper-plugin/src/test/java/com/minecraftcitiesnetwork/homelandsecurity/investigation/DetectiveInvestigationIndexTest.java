package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.role.police.DetectiveRoleImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationProgressSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationPersistenceService;


class DetectiveInvestigationIndexTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final HomelandSecurity plugin = Plugins.mock();
    // A disabled plugin suppresses persistence, while leaving the real manager/mutation path intact.
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp manager = new InvestigationManagerImp(
            Mockito.mock(InvestigationPersistenceService.class), plugin);
    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
    private final PluginManager events = Mockito.mock(PluginManager.class);

    DetectiveInvestigationIndexTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(events);
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void loadedAssignmentsReturnOnlyOwnCasesIncludingClosedCases() {
        var shared = add(caseWith(alice, bob));
        var closed = caseWith(alice);
        closed.setStatus(InvestigationStatus.SOLVED);
        add(closed);
        add(caseWith(bob));

        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice))
                .containsExactlyInAnyOrder(shared, closed);
        Assertions.assertThat(manager.detectiveHasInvestigations(alice)).isTrue();
        Assertions.assertThat(manager.detectiveHasInvestigations(UUID.randomUUID())).isFalse();
        var snapshot = manager.getInvestigationsByDetectiveUniqueIdentifier(alice);
        Assertions.assertThatThrownBy(snapshot::clear).isInstanceOf(UnsupportedOperationException.class);
        shared.removeDetective(alice);
        Assertions.assertThat(snapshot).containsExactlyInAnyOrder(shared, closed);
        closed.setStatus(InvestigationStatus.OPEN);
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(closed);
    }

    @Test
    void assignmentAndRemovalAreVisibleInsideTheirEvents() {
        var investigation = add(caseWith());
        Mockito.doAnswer(_ -> {
            Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
            return null;
        }).when(events).callEvent(ArgumentMatchers.isA(CaseDetectiveAssignedEvent.class));
        Mockito.doAnswer(_ -> {
            Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
            Assertions.assertThat(manager.detectiveHasInvestigations(alice)).isFalse();
            return null;
        }).when(events).callEvent(ArgumentMatchers.isA(CaseDetectiveUnassignedEvent.class));

        investigation.assignDetective(new DetectiveRoleImp(alice, 0));
        investigation.assignDetective(new DetectiveRoleImp(alice, 7));
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
        investigation.removeDetective(alice);
        investigation.removeDetective(alice);
        Mockito.verify(events, Mockito.times(1)).callEvent(ArgumentMatchers.isA(CaseDetectiveAssignedEvent.class));
        Mockito.verify(events, Mockito.times(1)).callEvent(ArgumentMatchers.isA(CaseDetectiveUnassignedEvent.class));
    }

    @Test
    void replacingOrDeletingACaseCannotLeaveOrResurrectOldMemberships() {
        var old = add(Mockito.spy(caseWith(alice)));
        var callback = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(old).setOnDetectivesChangedCallback(callback.capture());
        var replacement = caseWithId(old.uniqueIdentifier(), bob);
        add(replacement);
        callback.getValue().run(); // A callback already in flight when the replacement was installed.
        old.assignDetective(new DetectiveRoleImp(alice, 1));
        old.assignDetective(new DetectiveRoleImp(UUID.randomUUID(), 0));
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(bob)).containsExactly(replacement);

        manager.removeInvestigation(replacement);
        replacement.assignDetective(new DetectiveRoleImp(alice, 0));
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(bob)).isEmpty();
    }

    @Test
    void externalImplementationsRetainLiveMembershipLookups() {
        Investigation<?, ?> external = Mockito.mock(Investigation.class);
        Mockito.when(external.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        Mockito.when(external.victim()).thenAnswer(_ -> victim());
        manager.addInvestigation(external, false);
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        Mockito.when(external.isDetective(alice)).thenReturn(true);
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(external);
        Assertions.assertThat(manager.detectiveHasInvestigations(alice)).isTrue();
        Mockito.when(external.isDetective(alice)).thenReturn(false);
        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
    }

    @Test
    void indexedReadsStillDriveTheThrottledInactivityEvaluator() {
        var investigation = add(caseWith(alice));
        var config = Mockito.mock(InvestigationProgressSettings.class);
        var progress = Mockito.mock(InvestigationProgressManager.class);
        Mockito.when(plugin.investigationProgressConfig()).thenReturn(config);
        Mockito.when(plugin.investigationProgressManager()).thenReturn(progress);
        Mockito.when(config.isOpenInactivityEnabled()).thenReturn(true);
        Mockito.when(config.inactiveOpenDetectiveTimeMillis()).thenReturn(3_600_000L);
        Mockito.when(config.inactivityCheckIntervalMillis()).thenReturn(60_000L);
        Mockito.when(progress.listSessionsByInvestigation(investigation.uniqueIdentifier()))
                .thenReturn(CompletableFuture.completedFuture(List.of()));
        manager.inactivityEvaluator().arm();

        Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
        manager.getInvestigationsByDetectiveUniqueIdentifier(alice);
        Mockito.verify(progress, Mockito.times(1)).listSessionsByInvestigation(investigation.uniqueIdentifier());
    }

    @Test
    void repeatedLookupsNeverScanUnrelatedCasesEvenForPlayersWithoutCases() {
        var own = add(caseWith(alice));
        // A structural performance assertion: unrelated-case reads are forbidden, independent of
        // machine speed. This fails against the old O(players * all loaded investigations) lookup.
        for (int i = 0; i < 250; i++) {
            var unrelated = Mockito.spy(caseWith(bob));
            add(unrelated);
            Mockito.doThrow(new AssertionError("lookup scanned an unrelated case")).when(unrelated).isDetective(ArgumentMatchers.any(UUID.class));
            Mockito.doThrow(new AssertionError("lookup rebuilt memberships")).when(unrelated).detectives();
        }
        UUID unassigned = UUID.randomUUID();
        for (int i = 0; i < 100; i++) {
            Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(own);
            Assertions.assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(unassigned)).isEmpty();
            Assertions.assertThat(manager.detectiveHasInvestigations(unassigned)).isFalse();
        }
    }

    private MurderInvestigationImp add(MurderInvestigationImp investigation) {
        manager.addInvestigation(investigation, false);
        return investigation;
    }

    private MurderInvestigationImp caseWith(UUID... detectives) {
        return caseWithId(UUID.randomUUID(), detectives);
    }

    private MurderInvestigationImp caseWithId(UUID id, UUID... detectives) {
        List<DetectiveDto> assigned = Arrays.stream(detectives)
                .<DetectiveDto>map(player -> new DetectiveDtoImp(player, 0)).toList();
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        return new MurderInvestigationImp(id, victim(), List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), InvestigationStatus.OPEN, false, List.of(), corpse,
                Mockito.mock(FightDto.class), assigned);
    }

    private MurderVictim victim() {
        MurderVictim victim = Mockito.mock(MurderVictim.class);
        Mockito.when(victim.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        return victim;
    }
}
