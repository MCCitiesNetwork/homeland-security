package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.role.victim.MurderVictimImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationPersistenceService;

/**
 * The Closed section is held newest death first, so the Closed list sorts nothing on a page turn.
 */
class CaseBoardClosedOrderTest {

    private static final String CLOSED_ALL = "homelandsecurity.investigation.closed.all";
    private static final long DAY_MS = 86_400_000L;

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
    private final HomelandSecurity plugin = Plugins.mock();
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            Mockito.mock(InvestigationPersistenceService.class), plugin);

    private final MurderInvestigationImp diedSecond = add(solvedCaseDiedAt(Times.T0 + 2 * DAY_MS));
    private final MurderInvestigationImp diedThird = add(solvedCaseDiedAt(Times.T0 + 3 * DAY_MS));
    private final MurderInvestigationImp diedFirst = add(solvedCaseDiedAt(Times.T0 + DAY_MS));

    CaseBoardClosedOrderTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(Mockito.mock(PluginManager.class));
        EmergencyManager emergencies = Mockito.mock(EmergencyManager.class);
        Mockito.when(plugin.investigationManager()).thenReturn(cases);
        Mockito.when(plugin.emergencyManager()).thenReturn(emergencies);
        Mockito.when(emergencies.allReports()).thenReturn(CompletableFuture.completedFuture(List.of()));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void theClosedSectionIsNewestDeathFirstHoweverTheCasesWereAdded() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        Assertions.assertThat(board.casesIn(CaseSection.CLOSED)).containsExactly(diedThird, diedSecond, diedFirst);
    }

    @Test
    void aRefreshedBoardKeepsThatOrder() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();

        Assertions.assertThat(board.refreshed(viewer, plugin).casesIn(CaseSection.CLOSED))
                .containsExactly(diedThird, diedSecond, diedFirst);
    }

    @Test
    void aRefreshedBoardKeepsTheNamesAlreadyLookedUp() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();
        board.learn(Map.of(Players.ALICE, "Alice"));

        CaseBoardContents refreshed = board.refreshed(viewer, plugin);

        Assertions.assertThat(refreshed.unresolvedNames(refreshed.casesIn(CaseSection.CLOSED))).isEmpty();
        Assertions.assertThat(refreshed.searchText(diedThird)).contains("Alice");
    }

    @Test
    void theResultFilterReadsAStatusChangedSinceTheBoardWasGathered() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();
        Assertions.assertThat(closedWith(board, ClosedCasesQuery.Result.SOLVED)).contains(diedThird);

        diedThird.setStatus(InvestigationStatus.COLD);
        CaseBoardContents refreshed = board.refreshed(viewer, plugin);

        Assertions.assertThat(closedWith(refreshed, ClosedCasesQuery.Result.SOLVED)).doesNotContain(diedThird);
        Assertions.assertThat(closedWith(refreshed, ClosedCasesQuery.Result.COLD)).containsExactly(diedThird);
    }

    @Test
    void aFindLooksUpOnlyTheNamesOfTheCasesTheFiltersKeep() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        Assertions.assertThat(board.unresolvedNames(List.of())).isEmpty();
        Assertions.assertThat(board.unresolvedNames(List.of(diedThird))).containsExactly(Players.ALICE);
    }

    @Test
    void theFindTextReadsTheNamesLookedUpAndNotFoundOnesAsUnknown() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();
        List<Investigation<?, ?>> closed = board.casesIn(CaseSection.CLOSED);

        Assertions.assertThat(board.unresolvedNames(closed)).contains(Players.ALICE);
        board.learn(Map.of(Players.ALICE, "Alice"));

        Assertions.assertThat(board.unresolvedNames(closed)).isEmpty();
        Assertions.assertThat(board.searchText(diedThird)).contains("Alice");
    }

    @Test
    void aFindTextReadBeforeTheNamesAreInIsBuiltAgainOnceTheyAre() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        Assertions.assertThat(board.searchText(diedThird)).doesNotContain("Alice");
        board.learn(Map.of(Players.ALICE, "Alice"));

        Assertions.assertThat(board.searchText(diedThird)).contains("Alice");
    }

    @Test
    void aCommandOpensACaseOnlyWhereTheBoardWouldShowIt() {
        Player stranger = Mockito.mock(Player.class);
        Mockito.when(stranger.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(stranger.hasPermission(ArgumentMatchers.anyString())).thenReturn(false);

        Assertions.assertThat(CaseBoardContents.sectionFor(viewer(), diedThird)).contains(CaseSection.CLOSED);
        Assertions.assertThat(CaseBoardContents.opensFor(viewer(), diedThird)).isTrue();
        Assertions.assertThat(CaseBoardContents.sectionFor(stranger, diedThird)).isEmpty();
        Assertions.assertThat(CaseBoardContents.opensFor(stranger, diedThird)).isFalse();
    }

    private static List<Investigation<?, ?>> closedWith(CaseBoardContents board, ClosedCasesQuery.Result result) {
        return ClosedCasesQuery.of("", ClosedCasesQuery.Period.ALL_TIME, result, Times.T0 + 10 * DAY_MS, 1)
                .kept(board.casesIn(CaseSection.CLOSED));
    }

    private Player viewer() {
        Player viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(viewer.hasPermission(ArgumentMatchers.anyString())).thenAnswer(call -> CLOSED_ALL.equals(call.getArgument(0)));
        return viewer;
    }

    private MurderInvestigationImp add(MurderInvestigationImp investigation) {
        cases.addInvestigation(investigation, false);
        return investigation;
    }

    private static MurderInvestigationImp solvedCaseDiedAt(long diedAtEpochMs) {
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        Mockito.when(corpse.timeOfDeath()).thenReturn(TimestampDto.of(diedAtEpochMs));
        MurderVictimImp victim = new MurderVictimImp(Players.ALICE, new Location(null, 0, 64, 0), corpse,
                DeathCause.MELEE, List.of());
        return new MurderInvestigationImp(UUID.randomUUID(), victim, List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), InvestigationStatus.SOLVED, false, List.of(), corpse,
                Mockito.mock(FightDto.class), List.of());
    }
}
