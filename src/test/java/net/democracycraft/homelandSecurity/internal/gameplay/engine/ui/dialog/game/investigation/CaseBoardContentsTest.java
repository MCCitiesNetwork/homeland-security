package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.DetectiveDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.police.DetectiveRoleImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Which section of the case board a case sits in for a viewer, and which emergency reports are
 * still unanswered, over cases built from the production classes.
 */
class CaseBoardContentsTest {

    private static final String ACTIVE_ALL = "homelandsecurity.investigation.active.all";
    private static final String CLOSED_ALL = "homelandsecurity.investigation.closed.all";
    private static final long REPORTED_AT_MS = 1_700_000_000_000L;
    private static final long DIED_AT_MS = 1_650_000_000_000L;

    private final UUID alder = UUID.fromString("0a1d0000-0000-4000-8000-000000000001");
    private final UUID birch = UUID.fromString("0b1c0000-0000-4000-8000-000000000002");

    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            mock(InvestigationPersistenceService.class), plugin);
    private final EmergencyManager emergencies = mock(EmergencyManager.class);
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);

    /** Reported, and nobody holds it. */
    private final MurderInvestigationImp unclaimed = add(caseOf(InvestigationStatus.OPEN));
    /** Reported, but Birch has taken it since. */
    private final MurderInvestigationImp taken = add(caseOf(InvestigationStatus.OPEN, birch));
    /** Alder holds it. */
    private final MurderInvestigationImp alders = add(caseOf(InvestigationStatus.OPEN, alder));
    /** Birch holds it. */
    private final MurderInvestigationImp birchs = add(caseOf(InvestigationStatus.OPEN, birch));
    /** Alder solved it. */
    private final MurderInvestigationImp aldersSolved = add(caseOf(InvestigationStatus.SOLVED, alder));
    /** Birch solved it. */
    private final MurderInvestigationImp birchsSolved = add(caseOf(InvestigationStatus.SOLVED, birch));
    /** Nobody holds it and nobody reported it. */
    private final MurderInvestigationImp unreported = add(caseOf(InvestigationStatus.OPEN));

    private final EmergencyReportDto unclaimedReport = report(unclaimed.getUniqueIdentifier(), 1);
    private final EmergencyReportDto takenReport = report(taken.getUniqueIdentifier(), 2);
    private final EmergencyReportDto goneReport = report(UUID.fromString("90ae0000-0000-4000-8000-000000000009"), 3);

    CaseBoardContentsTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        when(plugin.getInvestigationManager()).thenReturn(cases);
        when(plugin.getEmergencyManager()).thenReturn(emergencies);
        when(emergencies.getAllReports()).thenReturn(
                CompletableFuture.completedFuture(List.of(unclaimedReport, takenReport, goneReport)));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void aReportIsUnansweredOnlyWhileNobodyHoldsItsCase() {
        assertThat(CaseBoardContents.unclaimed(cases, List.of(takenReport, unclaimedReport, goneReport)))
                .containsOnlyKeys(unclaimedReport)
                .containsEntry(unclaimedReport, unclaimed);
    }

    @Test
    void unansweredReportsKeepTheOrderTheyWereGiven() {
        MurderInvestigationImp second = add(caseOf(InvestigationStatus.OPEN));
        EmergencyReportDto later = report(second.getUniqueIdentifier(), 4);

        assertThat(CaseBoardContents.unclaimed(cases, List.of(later, unclaimedReport)).keySet())
                .containsExactly(later, unclaimedReport);
    }

    @Test
    void aViewerWithNoNodesSeesTheUnclaimedTheirOwnAndTheirOwnClosed() {
        CaseBoardContents board = boardFor(Set.of());

        assertThat(board.sectionOf(unclaimed)).contains(CaseSection.UNCLAIMED);
        assertThat(board.sectionOf(alders)).contains(CaseSection.YOURS);
        assertThat(board.sectionOf(aldersSolved)).contains(CaseSection.CLOSED);
        assertThat(board.sectionOf(taken)).isEmpty();
        assertThat(board.sectionOf(birchs)).isEmpty();
        assertThat(board.sectionOf(birchsSolved)).isEmpty();
        assertThat(board.sectionOf(unreported)).isEmpty();
    }

    @Test
    void theWiderNodesAddOtherDetectivesOpenAndClosedCases() {
        CaseBoardContents board = boardFor(Set.of(ACTIVE_ALL, CLOSED_ALL));

        assertThat(board.sectionOf(taken)).contains(CaseSection.OTHERS);
        assertThat(board.sectionOf(birchs)).contains(CaseSection.OTHERS);
        assertThat(board.sectionOf(birchsSolved)).contains(CaseSection.CLOSED);
        assertThat(board.sectionOf(unreported)).isEmpty();
    }

    @Test
    void eachCaseSitsInTheSectionItIsCountedIn() {
        CaseBoardContents board = boardFor(Set.of(ACTIVE_ALL, CLOSED_ALL));

        for (CaseSection section : CaseSection.values()) {
            assertThat(board.casesIn(section)).allMatch(investigation -> board.sectionOf(investigation).equals(Optional.of(section)));
        }
        assertThat(board.countFor(CaseSection.UNCLAIMED)).isEqualTo(1);
        assertThat(board.countFor(CaseSection.YOURS)).isEqualTo(1);
        assertThat(board.countFor(CaseSection.OTHERS)).isEqualTo(2);
        assertThat(board.countFor(CaseSection.CLOSED)).isEqualTo(2);
    }

    @Test
    void aCaseIsReadAsItStandsNotAsTheBoardWasGathered() {
        CaseBoardContents board = boardFor(Set.of());

        unclaimed.assignDetective(new DetectiveRoleImp(alder, 0));

        assertThat(board.sectionOf(unclaimed)).contains(CaseSection.YOURS);
    }

    private CaseBoardContents boardFor(Set<String> nodes) {
        Player viewer = mock(Player.class);
        when(viewer.getUniqueId()).thenReturn(alder);
        when(viewer.hasPermission(anyString())).thenAnswer(call -> nodes.contains(call.<String>getArgument(0)));
        return CaseBoardContents.gather(viewer, plugin).join();
    }

    private MurderInvestigationImp add(MurderInvestigationImp investigation) {
        cases.addInvestigation(investigation, false);
        return investigation;
    }

    private static EmergencyReportDto report(UUID caseId, int minute) {
        return new EmergencyReportDto(UUID.nameUUIDFromBytes(("report-" + minute).getBytes()), caseId,
                UUID.nameUUIDFromBytes(("reporter-" + minute).getBytes()), REPORTED_AT_MS + minute * 60_000L);
    }

    /** Each case dies a minute after the one before, so the Closed section has an order to sort by. */
    private static int deaths;

    private static MurderInvestigationImp caseOf(InvestigationStatus status, UUID... detectives) {
        List<DetectiveDto> assigned = Arrays.stream(detectives)
                .<DetectiveDto>map(player -> new DetectiveDtoImp(player, 0)).toList();
        Corpse<?> corpse = mock(Corpse.class);
        when(corpse.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        when(corpse.getTimeOfDeath()).thenReturn(TimestampDto.of(DIED_AT_MS + deaths++ * 60_000L));
        MurderVictim victim = mock(MurderVictim.class);
        when(victim.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        return new MurderInvestigationImp(UUID.randomUUID(), victim, List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), status, false, List.of(), corpse, mock(FightDto.class), assigned);
    }
}
