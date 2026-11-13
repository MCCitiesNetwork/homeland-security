package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveAssignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseDetectiveUnassignedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

class DetectiveInvestigationIndexTest {
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();
    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    // A disabled plugin suppresses persistence, while leaving the real manager/mutation path intact.
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp manager = new InvestigationManagerImp(
            mock(InvestigationPersistenceService.class), plugin);
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final PluginManager events = mock(PluginManager.class);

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

        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice))
                .containsExactlyInAnyOrder(shared, closed);
        assertThat(manager.detectiveHasInvestigations(alice)).isTrue();
        assertThat(manager.detectiveHasInvestigations(UUID.randomUUID())).isFalse();
        var snapshot = manager.getInvestigationsByDetectiveUniqueIdentifier(alice);
        assertThatThrownBy(snapshot::clear).isInstanceOf(UnsupportedOperationException.class);
        shared.removeDetective(alice);
        assertThat(snapshot).containsExactlyInAnyOrder(shared, closed);
        closed.setStatus(InvestigationStatus.OPEN);
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(closed);
    }

    @Test
    void assignmentAndRemovalAreVisibleInsideTheirEvents() {
        var investigation = add(caseWith());
        doAnswer(_ -> {
            assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
            return null;
        }).when(events).callEvent(isA(CaseDetectiveAssignedEvent.class));
        doAnswer(_ -> {
            assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
            assertThat(manager.detectiveHasInvestigations(alice)).isFalse();
            return null;
        }).when(events).callEvent(isA(CaseDetectiveUnassignedEvent.class));

        investigation.assignDetective(new DetectiveRoleImp(alice, 0));
        investigation.assignDetective(new DetectiveRoleImp(alice, 7));
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
        investigation.removeDetective(alice);
        investigation.removeDetective(alice);
        verify(events, times(1)).callEvent(isA(CaseDetectiveAssignedEvent.class));
        verify(events, times(1)).callEvent(isA(CaseDetectiveUnassignedEvent.class));
    }

    @Test
    void replacingOrDeletingACaseCannotLeaveOrResurrectOldMemberships() {
        var old = add(spy(caseWith(alice)));
        var callback = org.mockito.ArgumentCaptor.forClass(Runnable.class);
        verify(old).setOnDetectivesChangedCallback(callback.capture());
        var replacement = caseWithId(old.getUniqueIdentifier(), bob);
        add(replacement);
        callback.getValue().run(); // A callback already in flight when the replacement was installed.
        old.assignDetective(new DetectiveRoleImp(alice, 1));
        old.assignDetective(new DetectiveRoleImp(UUID.randomUUID(), 0));
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(bob)).containsExactly(replacement);

        manager.removeInvestigation(replacement);
        replacement.assignDetective(new DetectiveRoleImp(alice, 0));
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(bob)).isEmpty();
    }

    @Test
    void externalImplementationsRetainLiveMembershipLookups() {
        Investigation<?, ?> external = mock(Investigation.class);
        when(external.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        when(external.getVictim()).thenAnswer(_ -> victim());
        manager.addInvestigation(external, false);
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
        when(external.isDetective(alice)).thenReturn(true);
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(external);
        assertThat(manager.detectiveHasInvestigations(alice)).isTrue();
        when(external.isDetective(alice)).thenReturn(false);
        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).isEmpty();
    }

    @Test
    void indexedReadsStillDriveTheThrottledInactivityEvaluator() {
        var investigation = add(caseWith(alice));
        var config = mock(net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationProgressConfig.class);
        var progress = mock(net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager.class);
        when(plugin.getInvestigationProgressConfig()).thenReturn(config);
        when(plugin.getInvestigationProgressManager()).thenReturn(progress);
        when(config.isOpenInactivityEnabled()).thenReturn(true);
        when(config.getInactiveOpenDetectiveTimeMillis()).thenReturn(3_600_000L);
        when(config.getInactivityCheckIntervalMillis()).thenReturn(60_000L);
        when(progress.listSessionsByInvestigation(investigation.getUniqueIdentifier()))
                .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(List.of()));
        manager.getInactivityEvaluator().arm();

        assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(investigation);
        manager.getInvestigationsByDetectiveUniqueIdentifier(alice);
        verify(progress, times(1)).listSessionsByInvestigation(investigation.getUniqueIdentifier());
    }

    @Test
    void repeatedLookupsNeverScanUnrelatedCasesEvenForPlayersWithoutCases() {
        var own = add(caseWith(alice));
        // A structural performance assertion: unrelated-case reads are forbidden, independent of
        // machine speed. This fails against the old O(players * all loaded investigations) lookup.
        for (int i = 0; i < 250; i++) {
            var unrelated = spy(caseWith(bob));
            add(unrelated);
            doThrow(new AssertionError("lookup scanned an unrelated case")).when(unrelated).isDetective(any(UUID.class));
            doThrow(new AssertionError("lookup rebuilt memberships")).when(unrelated).getDetectives();
        }
        UUID unassigned = UUID.randomUUID();
        for (int i = 0; i < 100; i++) {
            assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(alice)).containsExactly(own);
            assertThat(manager.getInvestigationsByDetectiveUniqueIdentifier(unassigned)).isEmpty();
            assertThat(manager.detectiveHasInvestigations(unassigned)).isFalse();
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
        Corpse<?> corpse = mock(Corpse.class);
        when(corpse.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        return new MurderInvestigationImp(id, victim(), List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), InvestigationStatus.OPEN, false, List.of(), corpse,
                mock(FightDto.class), assigned);
    }

    private MurderVictim victim() {
        MurderVictim victim = mock(MurderVictim.class);
        when(victim.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        return victim;
    }
}
