package com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;


/**
 * Why a claim would be refused before it is clicked, which is what the claim screen leaves its Claim
 * button out by: the same checks the click makes, in the same order.
 */
class CaseClaimTest {

    private final UUID caseId = UUID.randomUUID();
    private final UUID detectiveId = UUID.randomUUID();
    private final HomelandSecurity plugin = Plugins.mock();
    private final InvestigationManager manager = Mockito.mock(InvestigationManager.class);
    private final InvestigationLifecycleSettings lifecycle = Mockito.mock(InvestigationLifecycleSettings.class);
    private final Investigation<?, ?> investigation = Mockito.mock(Investigation.class);
    private final Investigation<?, ?> otherCase = Mockito.mock(Investigation.class);
    private final Player detective = Mockito.mock(Player.class);

    @BeforeEach
    void setUp() {
        Mockito.when(plugin.investigationLifecycleConfig()).thenReturn(lifecycle);
        Mockito.doReturn(Optional.of(investigation)).when(manager).getInvestigation(caseId);
        Mockito.doReturn(List.of()).when(manager).getInvestigationsByDetectiveUniqueIdentifier(detectiveId);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.REPORTED);
        Mockito.doReturn(victimOf(UUID.randomUUID())).when(investigation).victim();
        Mockito.when(otherCase.status()).thenReturn(InvestigationStatus.OPEN);
        Mockito.when(detective.getUniqueId()).thenReturn(detectiveId);
        Mockito.when(detective.hasPermission(HomelandSecurityPermission.DETECTIVE.toString())).thenReturn(true);
        Mockito.when(lifecycle.isWorkloadLimitEnabled()).thenReturn(true);
        Mockito.when(lifecycle.maxActiveInvestigationsPerDetective()).thenReturn(1);
    }

    @Test
    @DisplayName("a detective under their limit may claim a reported case")
    void aDetectiveMayClaimAReportedCase() {
        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig, caseId)).isEmpty();
    }

    @Test
    @DisplayName("somebody who is not a detective is told so")
    void notADetective() {
        Mockito.when(detective.hasPermission(HomelandSecurityPermission.DETECTIVE.toString())).thenReturn(false);

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig,
                caseId)).contains(MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
    }

    @Test
    @DisplayName("a detective at their case limit is told so")
    void atTheLimit() {
        Mockito.doReturn(List.of(otherCase)).when(manager).getInvestigationsByDetectiveUniqueIdentifier(detectiveId);

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig,
                caseId)).contains(MessageKeys.EMERGENCY_CLAIM_AT_LIMIT);
    }

    @Test
    @DisplayName("the victim of a case may not claim it")
    void theVictimMayNotClaim() {
        Mockito.doReturn(victimOf(detectiveId)).when(investigation).victim();

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig,
                caseId)).contains(MessageKeys.EMERGENCY_CLAIM_INVOLVED);
    }

    @Test
    @DisplayName("a suspect in a case may not claim it")
    void aSuspectMayNotClaim() {
        Mockito.when(investigation.isPerpetrator(detectiveId)).thenReturn(true);

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig,
                caseId)).contains(MessageKeys.EMERGENCY_CLAIM_INVOLVED);
    }

    private static @NotNull Victim victimOf(@NotNull UUID id) {
        Victim victim = Mockito.mock(Victim.class);
        Mockito.when(victim.uniqueIdentifier()).thenReturn(id);
        return victim;
    }

    @Test
    @DisplayName("a case somebody has claimed is taken")
    void aClaimedCaseIsTaken() {
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig,
                caseId)).contains(MessageKeys.EMERGENCY_CLAIM_CASE_TAKEN);
    }

    @Test
    @DisplayName("a case gone from play is unavailable")
    void aCaseGoneIsUnavailable() {
        Mockito.doReturn(Optional.empty()).when(manager).getInvestigation(caseId);

        Assertions.assertThat(CaseClaim.refusal(detective, () -> manager, plugin::investigationLifecycleConfig, caseId))
                .contains(MessageKeys.EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE);
    }
}
