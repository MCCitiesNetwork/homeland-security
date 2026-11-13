package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Times.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * The Closed section is held newest death first, so the Closed list sorts nothing on a page turn.
 */
class CaseBoardClosedOrderTest {

    private static final String CLOSED_ALL = "homelandsecurity.investigation.closed.all";
    private static final long DAY_MS = 86_400_000L;

    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final HomelandSecurity plugin = mock(HomelandSecurity.class);
    @SuppressWarnings("unchecked")
    private final InvestigationManagerImp cases = new InvestigationManagerImp(
            mock(InvestigationPersistenceService.class), plugin);

    private final MurderInvestigationImp diedSecond = add(solvedCaseDiedAt(T0 + 2 * DAY_MS));
    private final MurderInvestigationImp diedThird = add(solvedCaseDiedAt(T0 + 3 * DAY_MS));
    private final MurderInvestigationImp diedFirst = add(solvedCaseDiedAt(T0 + DAY_MS));

    CaseBoardClosedOrderTest() {
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        EmergencyManager emergencies = mock(EmergencyManager.class);
        when(plugin.getInvestigationManager()).thenReturn(cases);
        when(plugin.getEmergencyManager()).thenReturn(emergencies);
        when(emergencies.getAllReports()).thenReturn(CompletableFuture.completedFuture(List.of()));
    }

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void theClosedSectionIsNewestDeathFirstHoweverTheCasesWereAdded() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        assertThat(board.casesIn(CaseSection.CLOSED)).containsExactly(diedThird, diedSecond, diedFirst);
    }

    @Test
    void aRefreshedBoardKeepsThatOrder() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();

        assertThat(board.refreshed(viewer, plugin).casesIn(CaseSection.CLOSED))
                .containsExactly(diedThird, diedSecond, diedFirst);
    }

    @Test
    void aRefreshedBoardKeepsTheNamesAlreadyLookedUp() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();
        board.learn(Map.of(ALICE, "Alice"));

        CaseBoardContents refreshed = board.refreshed(viewer, plugin);

        assertThat(refreshed.unresolvedNames(refreshed.casesIn(CaseSection.CLOSED))).isEmpty();
        assertThat(refreshed.searchText(diedThird)).contains("Alice");
    }

    @Test
    void theResultFilterReadsAStatusChangedSinceTheBoardWasGathered() {
        Player viewer = viewer();
        CaseBoardContents board = CaseBoardContents.gather(viewer, plugin).join();
        assertThat(closedWith(board, ClosedCasesQuery.Result.SOLVED)).contains(diedThird);

        diedThird.setStatus(InvestigationStatus.COLD);
        CaseBoardContents refreshed = board.refreshed(viewer, plugin);

        assertThat(closedWith(refreshed, ClosedCasesQuery.Result.SOLVED)).doesNotContain(diedThird);
        assertThat(closedWith(refreshed, ClosedCasesQuery.Result.COLD)).containsExactly(diedThird);
    }

    @Test
    void aFindLooksUpOnlyTheNamesOfTheCasesTheFiltersKeep() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        assertThat(board.unresolvedNames(List.of())).isEmpty();
        assertThat(board.unresolvedNames(List.of(diedThird))).containsExactly(ALICE);
    }

    @Test
    void theFindTextReadsTheNamesLookedUpAndNotFoundOnesAsUnknown() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();
        List<Investigation<?, ?>> closed = board.casesIn(CaseSection.CLOSED);

        assertThat(board.unresolvedNames(closed)).contains(ALICE);
        board.learn(Map.of(ALICE, "Alice"));

        assertThat(board.unresolvedNames(closed)).isEmpty();
        assertThat(board.searchText(diedThird)).contains("Alice");
    }

    @Test
    void aFindTextReadBeforeTheNamesAreInIsBuiltAgainOnceTheyAre() {
        CaseBoardContents board = CaseBoardContents.gather(viewer(), plugin).join();

        assertThat(board.searchText(diedThird)).doesNotContain("Alice");
        board.learn(Map.of(ALICE, "Alice"));

        assertThat(board.searchText(diedThird)).contains("Alice");
    }

    @Test
    void aCommandOpensACaseOnlyWhereTheBoardWouldShowIt() {
        Player stranger = mock(Player.class);
        when(stranger.getUniqueId()).thenReturn(BOB);
        when(stranger.hasPermission(anyString())).thenReturn(false);

        assertThat(CaseBoardContents.sectionFor(viewer(), diedThird)).contains(CaseSection.CLOSED);
        assertThat(CaseBoardContents.opensFor(viewer(), diedThird)).isTrue();
        assertThat(CaseBoardContents.sectionFor(stranger, diedThird)).isEmpty();
        assertThat(CaseBoardContents.opensFor(stranger, diedThird)).isFalse();
    }

    private static List<Investigation<?, ?>> closedWith(CaseBoardContents board, ClosedCasesQuery.Result result) {
        return ClosedCasesQuery.of("", ClosedCasesQuery.Period.ALL_TIME, result, T0 + 10 * DAY_MS, 1)
                .kept(board.casesIn(CaseSection.CLOSED));
    }

    private Player viewer() {
        Player viewer = mock(Player.class);
        when(viewer.getUniqueId()).thenReturn(BOB);
        when(viewer.hasPermission(anyString())).thenAnswer(call -> CLOSED_ALL.equals(call.getArgument(0)));
        return viewer;
    }

    private MurderInvestigationImp add(MurderInvestigationImp investigation) {
        cases.addInvestigation(investigation, false);
        return investigation;
    }

    private static MurderInvestigationImp solvedCaseDiedAt(long diedAtEpochMs) {
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> corpse = mock(Corpse.class);
        when(corpse.getUniqueIdentifier()).thenReturn(UUID.randomUUID());
        when(corpse.getTimeOfDeath()).thenReturn(TimestampDto.of(diedAtEpochMs));
        MurderVictimImp victim = new MurderVictimImp(ALICE, new Location(null, 0, 64, 0), corpse,
                DeathCause.MELEE, List.of());
        return new MurderInvestigationImp(UUID.randomUUID(), victim, List.of(), new Location(null, 0, 64, 0),
                Component.text("Test case"), InvestigationStatus.SOLVED, false, List.of(), corpse,
                mock(FightDto.class), List.of());
    }
}
