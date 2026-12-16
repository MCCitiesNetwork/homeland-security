package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Taking a case out of play, which a void does, against deleting it. Only a delete leaves the
 * tombstone that refuses every later save, so a case brought back after a void can save again.
 */
class InvestigationManagerImpUnloadTest {

    private static final UUID CASE = Players.named("case");
    private static final UUID VICTIM = Players.ALICE;

    private final InvestigationManagerImp manager = new InvestigationManagerImp(Plugins.mock());
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);

    InvestigationManagerImpUnloadTest() {
        MurderVictim victim = Mockito.mock(MurderVictim.class);
        Mockito.when(victim.uniqueIdentifier()).thenReturn(VICTIM);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.when(investigation.victim()).thenReturn(victim);
        Mockito.when(investigation.perpetrators()).thenReturn(List.of());
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.SOLVED);
    }

    @Test
    @DisplayName("an unloaded case is gone from every lookup but not marked deleted")
    void anUnloadedCaseIsNotDeleted() {
        manager.addInvestigation(investigation, false);

        manager.unloadInvestigation(investigation);

        Assertions.assertThat(manager.getInvestigation(CASE)).isEmpty();
        Assertions.assertThat(manager.getInvestigationsByVictimUniqueIdentifier(VICTIM)).isEmpty();
        Assertions.assertThat(manager.getInvestigationsByType(MurderInvestigation.class)).isEmpty();
        Assertions.assertThat(manager.isDeleted(CASE)).isFalse();
    }

    @Test
    @DisplayName("a removed case is gone and marked deleted, so no later save brings it back")
    void aRemovedCaseIsDeleted() {
        manager.addInvestigation(investigation, false);

        manager.removeInvestigation(investigation);

        Assertions.assertThat(manager.getInvestigation(CASE)).isEmpty();
        Assertions.assertThat(manager.isDeleted(CASE)).isTrue();
    }

    @Test
    @DisplayName("a case is live once added, and no longer once unloaded")
    void aCaseIsLiveUntilUnloaded() {
        manager.addInvestigation(investigation, false);
        Assertions.assertThat(manager.isLive(investigation)).isTrue();

        manager.unloadInvestigation(investigation);

        Assertions.assertThat(manager.isLive(investigation)).isFalse();
    }

    @Test
    @DisplayName("a removed case is not live")
    void aRemovedCaseIsNotLive() {
        manager.addInvestigation(investigation, false);

        manager.removeInvestigation(investigation);

        Assertions.assertThat(manager.isLive(investigation)).isFalse();
    }

    @Test
    @DisplayName("another instance of the same case is not live, only the one the manager holds")
    void anotherInstanceWithTheSameIdIsNotLive() {
        MurderInvestigation copy = Mockito.mock(MurderInvestigation.class);
        Mockito.when(copy.uniqueIdentifier()).thenReturn(CASE);
        manager.addInvestigation(investigation, false);

        Assertions.assertThat(manager.isLive(copy)).isFalse();
        Assertions.assertThat(manager.isLive(investigation)).isTrue();
    }
}
