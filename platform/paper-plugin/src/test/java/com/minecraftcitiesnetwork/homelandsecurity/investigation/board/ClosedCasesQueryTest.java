package com.minecraftcitiesnetwork.homelandsecurity.investigation.board;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


import java.util.List;
import java.util.Map;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.role.victim.MurderVictimImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;

/**
 * The Closed list's date and result filters, its find box and its order, over the production case
 * class: the filters read each case's death and status as it stands.
 */
class ClosedCasesQueryTest {

    private static final long DAY_MS = 86_400_000L;
    private static final long NOW_MS = 1_750_000_000_000L;

    private static final UUID ALDER = UUID.fromString("0a1d0000-0000-4000-8000-000000000001");
    private static final UUID BIRCH = UUID.fromString("0b1c0000-0000-4000-8000-000000000002");
    private static final UUID CEDAR = UUID.fromString("0cede000-0000-4000-8000-000000000003");
    private static final Map<UUID, String> NAMES = Map.of(ALDER, "Alder", BIRCH, "Birch", CEDAR, "Cedar");

    /** Solved, died exactly 7 days ago. */
    private static final Investigation<?, ?> WEEK = closed("a1a1a1a1", InvestigationStatus.SOLVED, NOW_MS - 7 * DAY_MS, ALDER);
    /** Cold, died 7 days and 1 ms ago. */
    private static final Investigation<?, ?> PAST_WEEK =
            closed("b2b2b2b2", InvestigationStatus.COLD, NOW_MS - 7 * DAY_MS - 1, BIRCH);
    /** Solved, died exactly 30 days ago. */
    private static final Investigation<?, ?> MONTH = closed("c3c3c3c3", InvestigationStatus.SOLVED, NOW_MS - 30 * DAY_MS, CEDAR);
    /** Cold, died 30 days and 1 ms ago. */
    private static final Investigation<?, ?> PAST_MONTH =
            closed("d4d4d4d4", InvestigationStatus.COLD, NOW_MS - 30 * DAY_MS - 1, ALDER);
    /** Solved, died exactly 90 days ago. */
    private static final Investigation<?, ?> QUARTER =
            closed("e5e5e5e5", InvestigationStatus.SOLVED, NOW_MS - 90 * DAY_MS, BIRCH);
    /** Cold, died 400 days ago. */
    private static final Investigation<?, ?> LONG_AGO = closed("f6f6f6f6", InvestigationStatus.COLD, NOW_MS - 400 * DAY_MS, CEDAR);

    /** As the board holds them: newest death first. */
    private static final List<Investigation<?, ?>> CASES = List.of(WEEK, PAST_WEEK, MONTH, PAST_MONTH, QUARTER, LONG_AGO);

    /** A closed case whose id starts with {@code reference}, from the production case class. */
    private static Investigation<?, ?> closed(String reference, InvestigationStatus status, long diedAt, UUID victim) {
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.randomUUID());
        Mockito.when(corpse.timeOfDeath()).thenReturn(TimestampDto.of(diedAt));
        Location scene = new Location(null, 0, 64, 0);
        return new MurderInvestigationImp(UUID.fromString(reference + "-0000-4000-8000-000000000000"),
                new MurderVictimImp(victim, scene, corpse, DeathCause.MELEE, List.of()), List.of(), scene,
                Component.text("Test case"), status, false, List.of(), corpse, Mockito.mock(FightDto.class), List.of());
    }

    private static ListPage<Investigation<?, ?>> run(String find, ClosedCasesQuery.Period period,
                                                     ClosedCasesQuery.Result result) {
        return ClosedCasesQuery.of(find, period, result, NOW_MS, 1)
                .apply(CASES, investigation -> CaseFind.searchText(CaseFacts.of(investigation), NAMES::get), 20);
    }

    @Test
    void sevenDaysKeepsADeathExactlyAWeekAgoAndDropsOneAMillisecondOlder() {
        Assertions.assertThat(run("", ClosedCasesQuery.Period.LAST_7_DAYS, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(WEEK);
    }

    @Test
    void thirtyDaysKeepsADeathExactlyThirtyDaysAgoNewestFirst() {
        Assertions.assertThat(run("", ClosedCasesQuery.Period.LAST_30_DAYS, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(WEEK, PAST_WEEK, MONTH);
    }

    @Test
    void ninetyDaysKeepsADeathExactlyNinetyDaysAgo() {
        Assertions.assertThat(run("", ClosedCasesQuery.Period.LAST_90_DAYS, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(WEEK, PAST_WEEK, MONTH, PAST_MONTH, QUARTER);
    }

    @Test
    void allTimeKeepsEveryCase() {
        ListPage<Investigation<?, ?>> page = run("", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.ALL);

        Assertions.assertThat(page.items()).containsExactly(WEEK, PAST_WEEK, MONTH, PAST_MONTH, QUARTER, LONG_AGO);
        Assertions.assertThat(page.total()).isEqualTo(6);
    }

    @Test
    void theResultFilterKeepsOnlySolvedOrOnlyCold() {
        Assertions.assertThat(run("", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.SOLVED).items())
                .containsExactly(WEEK, MONTH, QUARTER);
        Assertions.assertThat(run("", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.COLD).items())
                .containsExactly(PAST_WEEK, PAST_MONTH, LONG_AGO);
    }

    @Test
    void theFindBoxMatchesAReferenceWithOrWithoutItsHyphenOrAName() {
        Assertions.assertThat(run("c3c3-c3c3", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(MONTH);
        Assertions.assertThat(run("C3C3C3C3", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(MONTH);
        Assertions.assertThat(run("alder", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.ALL).items())
                .containsExactly(WEEK, PAST_MONTH);
    }

    @Test
    void theQueryKeepsTheOrderTheCasesComeIn() {
        List<Investigation<?, ?>> oldestFirst = CASES.reversed();

        Assertions.assertThat(ClosedCasesQuery.of("", ClosedCasesQuery.Period.ALL_TIME, ClosedCasesQuery.Result.ALL, NOW_MS, 1)
                .apply(oldestFirst, _ -> "", 20).items()).containsExactlyElementsOf(oldestFirst);
    }

    @Test
    void anOptionIdReadsBackAsItsOption() {
        for (ClosedCasesQuery.Period period : ClosedCasesQuery.Period.values()) {
            Assertions.assertThat(ClosedCasesQuery.Period.fromId(period.id())).contains(period);
        }
        for (ClosedCasesQuery.Result result : ClosedCasesQuery.Result.values()) {
            Assertions.assertThat(ClosedCasesQuery.Result.fromId(result.id())).contains(result);
        }
        Assertions.assertThat(ClosedCasesQuery.Period.fromId("forever")).isEmpty();
    }
}
