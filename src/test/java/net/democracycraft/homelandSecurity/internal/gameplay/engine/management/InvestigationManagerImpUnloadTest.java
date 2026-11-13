package net.democracycraft.homelandSecurity.internal.gameplay.engine.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Taking a case out of play, which a void does, against deleting it. Only a delete leaves the
 * tombstone that refuses every later save, so a case brought back after a void can save again.
 */
class InvestigationManagerImpUnloadTest {

    private static final UUID CASE = Players.named("case");
    private static final UUID VICTIM = Players.ALICE;

    private final InvestigationManagerImp manager = new InvestigationManagerImp(null, mock(HomelandSecurity.class));
    private final MurderInvestigation investigation = mock(MurderInvestigation.class);

    InvestigationManagerImpUnloadTest() {
        MurderVictim victim = mock(MurderVictim.class);
        when(victim.getUniqueIdentifier()).thenReturn(VICTIM);
        when(investigation.getUniqueIdentifier()).thenReturn(CASE);
        when(investigation.getVictim()).thenReturn(victim);
        when(investigation.getPerpetrators()).thenReturn(List.of());
        when(investigation.getStatus()).thenReturn(InvestigationStatus.SOLVED);
    }

    @Test
    @DisplayName("an unloaded case is gone from every lookup but not marked deleted")
    void anUnloadedCaseIsNotDeleted() {
        manager.addInvestigation(investigation, false);

        manager.unloadInvestigation(investigation);

        assertThat(manager.getInvestigation(CASE)).isNull();
        assertThat(manager.getInvestigationsByVictimUniqueIdentifier(VICTIM)).isEmpty();
        assertThat(manager.getInvestigationsByType(MurderInvestigation.class)).isEmpty();
        assertThat(manager.isDeleted(CASE)).isFalse();
    }

    @Test
    @DisplayName("a removed case is gone and marked deleted, so no later save brings it back")
    void aRemovedCaseIsDeleted() {
        manager.addInvestigation(investigation, false);

        manager.removeInvestigation(investigation);

        assertThat(manager.getInvestigation(CASE)).isNull();
        assertThat(manager.isDeleted(CASE)).isTrue();
    }

    @Test
    @DisplayName("a case is live once added, and no longer once unloaded")
    void aCaseIsLiveUntilUnloaded() {
        manager.addInvestigation(investigation, false);
        assertThat(manager.isLive(investigation)).isTrue();

        manager.unloadInvestigation(investigation);

        assertThat(manager.isLive(investigation)).isFalse();
    }

    @Test
    @DisplayName("a removed case is not live")
    void aRemovedCaseIsNotLive() {
        manager.addInvestigation(investigation, false);

        manager.removeInvestigation(investigation);

        assertThat(manager.isLive(investigation)).isFalse();
    }

    @Test
    @DisplayName("another instance of the same case is not live, only the one the manager holds")
    void anotherInstanceWithTheSameIdIsNotLive() {
        MurderInvestigation copy = mock(MurderInvestigation.class);
        when(copy.getUniqueIdentifier()).thenReturn(CASE);
        manager.addInvestigation(investigation, false);

        assertThat(manager.isLive(copy)).isFalse();
        assertThat(manager.isLive(investigation)).isTrue();
    }
}
