package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DetectiveDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyReportDto;
import com.minecraftcitiesnetwork.homelandsecurity.role.police.DetectiveRoleImp;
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
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.DetectiveDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationPersistenceService;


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

    private final HomelandSecurity plugin = Plugins.mock();
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            Mockito.mock(InvestigationPersistenceService.class), plugin);
    private final EmergencyManager emergencies = Mockito.mock(EmergencyManager.class);
    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);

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

    private final EmergencyReportDto unclaimedReport = report(unclaimed.uniqueIdentifier(), 1);
    private final EmergencyReportDto takenReport = report(taken.uniqueIdentifier(), 2);
    private final EmergencyReportDto goneReport = report(UUID.fromString("90ae0000-0000-4000-8000-000000000009"), 3);

    CaseBoardContentsTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(Mockito.mock(PluginManager.class));
        Mockito.when(plugin.investigationManager()).thenReturn(cases);
        Mockito.when(plugin.emergencyManager()).thenReturn(emergencies);
        Mockito.when(emergencies.allReports()).thenReturn(
                CompletableFuture.completedFuture(List.of(unclaimedReport, takenReport, goneReport)));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void aReportIsUnansweredOnlyWhileNobodyHoldsItsCase() {
        Assertions.assertThat(CaseBoardContents.unclaimed(cases, List.of(takenReport, unclaimedReport, goneReport)))
                .containsOnlyKeys(unclaimedReport)
                .containsEntry(unclaimedReport, unclaimed);
    }

    @Test
    void unansweredReportsKeepTheOrderTheyWereGiven() {
        MurderInvestigationImp second = add(caseOf(InvestigationStatus.OPEN));
        EmergencyReportDto later = report(second.uniqueIdentifier(), 4);

        Assertions.assertThat(CaseBoardContents.unclaimed(cases, List.of(later, unclaimedReport)).keySet())
                .containsExactly(later, unclaimedReport);
    }

    @Test
    void aViewerWithNoNodesSeesTheUnclaimedTheirOwnAndTheirOwnClosed() {
        CaseBoardContents board = boardFor(Set.of());

        Assertions.assertThat(board.sectionOf(unclaimed)).contains(CaseSection.UNCLAIMED);
        Assertions.assertThat(board.sectionOf(alders)).contains(CaseSection.YOURS);
        Assertions.assertThat(board.sectionOf(aldersSolved)).contains(CaseSection.CLOSED);
        Assertions.assertThat(board.sectionOf(taken)).isEmpty();
        Assertions.assertThat(board.sectionOf(birchs)).isEmpty();
        Assertions.assertThat(board.sectionOf(birchsSolved)).isEmpty();
        Assertions.assertThat(board.sectionOf(unreported)).isEmpty();
    }

    @Test
    void theWiderNodesAddOtherDetectivesOpenAndClosedCases() {
        CaseBoardContents board = boardFor(Set.of(ACTIVE_ALL, CLOSED_ALL));

        Assertions.assertThat(board.sectionOf(taken)).contains(CaseSection.OTHERS);
        Assertions.assertThat(board.sectionOf(birchs)).contains(CaseSection.OTHERS);
        Assertions.assertThat(board.sectionOf(birchsSolved)).contains(CaseSection.CLOSED);
        Assertions.assertThat(board.sectionOf(unreported)).isEmpty();
    }

    @Test
    void eachCaseSitsInTheSectionItIsCountedIn() {
        CaseBoardContents board = boardFor(Set.of(ACTIVE_ALL, CLOSED_ALL));

        for (CaseSection section : CaseSection.values()) {
            Assertions.assertThat(board.casesIn(section)).allMatch(investigation -> board.sectionOf(investigation).equals(Optional.of(section)));
        }
        Assertions.assertThat(board.countFor(CaseSection.UNCLAIMED)).isEqualTo(1);
        Assertions.assertThat(board.countFor(CaseSection.YOURS)).isEqualTo(1);
        Assertions.assertThat(board.countFor(CaseSection.OTHERS)).isEqualTo(2);
        Assertions.assertThat(board.countFor(CaseSection.CLOSED)).isEqualTo(2);
    }

    @Test
    void aCaseIsReadAsItStandsNotAsTheBoardWasGathered() {
        CaseBoardContents board = boardFor(Set.of());

        unclaimed.assignDetective(new DetectiveRoleImp(alder, 0));

        Assertions.assertThat(board.sectionOf(unclaimed)).contains(CaseSection.YOURS);
    }

    private CaseBoardContents boardFor(Set<String> nodes) {
        Player viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(alder);
        Mockito.when(viewer.hasPermission(ArgumentMatchers.anyString())).thenAnswer(call -> nodes.contains(call.<String>getArgument(0)));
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
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        Mockito.when(corpse.timeOfDeath()).thenReturn(TimestampDto.of(DIED_AT_MS + deaths++ * 60_000L));
        MurderVictim victim = Mockito.mock(MurderVictim.class);
        Mockito.when(victim.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        return new MurderInvestigationImp(UUID.randomUUID(), victim, List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), status, false, List.of(), corpse, Mockito.mock(FightDto.class), assigned);
    }
}
