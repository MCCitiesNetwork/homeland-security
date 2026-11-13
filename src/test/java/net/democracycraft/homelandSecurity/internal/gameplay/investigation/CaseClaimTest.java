package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Why a claim would be refused before it is clicked, which is what the claim screen leaves its Claim
 * button out by: the same checks the click makes, in the same order.
 */
class CaseClaimTest {

    private final UUID caseId = UUID.randomUUID();
    private final UUID detectiveId = UUID.randomUUID();
    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    private final InvestigationManagerImp manager = mock(InvestigationManagerImp.class);
    private final InvestigationLifecycleConfig lifecycle = mock(InvestigationLifecycleConfig.class);
    private final Investigation<?, ?> investigation = mock(Investigation.class);
    private final Investigation<?, ?> otherCase = mock(Investigation.class);
    private final Player detective = mock(Player.class);

    @BeforeEach
    void setUp() {
        when(plugin.getInvestigationManager()).thenReturn(manager);
        when(plugin.getInvestigationLifecycleConfig()).thenReturn(lifecycle);
        doReturn(investigation).when(manager).getInvestigation(caseId);
        doReturn(List.of()).when(manager).getInvestigationsByDetectiveUniqueIdentifier(detectiveId);
        when(investigation.getStatus()).thenReturn(InvestigationStatus.REPORTED);
        when(otherCase.getStatus()).thenReturn(InvestigationStatus.OPEN);
        when(detective.getUniqueId()).thenReturn(detectiveId);
        when(detective.hasPermission(HomelandSecurityPermission.DETECTIVE.toString())).thenReturn(true);
        when(lifecycle.isWorkloadLimitEnabled()).thenReturn(true);
        when(lifecycle.maxActiveInvestigationsPerDetective()).thenReturn(1);
    }

    @Test
    @DisplayName("a detective under their limit may claim a reported case")
    void aDetectiveMayClaimAReportedCase() {
        assertThat(CaseClaim.refusal(detective, plugin, caseId)).isEmpty();
    }

    @Test
    @DisplayName("somebody who is not a detective is told so")
    void notADetective() {
        when(detective.hasPermission(HomelandSecurityPermission.DETECTIVE.toString())).thenReturn(false);

        assertThat(CaseClaim.refusal(detective, plugin, caseId)).contains(MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
    }

    @Test
    @DisplayName("a detective at their case limit is told so")
    void atTheLimit() {
        doReturn(List.of(otherCase)).when(manager).getInvestigationsByDetectiveUniqueIdentifier(detectiveId);

        assertThat(CaseClaim.refusal(detective, plugin, caseId)).contains(MessageKeys.EMERGENCY_CLAIM_AT_LIMIT);
    }

    @Test
    @DisplayName("a case somebody has claimed is taken")
    void aClaimedCaseIsTaken() {
        when(investigation.getStatus()).thenReturn(InvestigationStatus.OPEN);

        assertThat(CaseClaim.refusal(detective, plugin, caseId)).contains(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
    }

    @Test
    @DisplayName("a case gone from play is unavailable")
    void aCaseGoneIsUnavailable() {
        doReturn(null).when(manager).getInvestigation(caseId);

        assertThat(CaseClaim.refusal(detective, plugin, caseId))
                .contains(MessageKeys.EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE);
    }
}
