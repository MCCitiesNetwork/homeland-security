package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMapper;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Players join while the boot is still loading the cases, before there is a jail to ask. A record read
 * then waits for the jail history: it neither fails nor is kept for the session without it.
 */
class PlayerRecordManagerImpTest {

    private final JailHistoryDto jailed =
            JailHistoryDto.createJail(Players.ALICE, "player:Officer", "Trespass", "cell-block-a", 600_000L);
    private final CompletableFuture<JailingManager> jailHistoryLoaded = new CompletableFuture<>();
    private JailingManager jailing;
    private HomelandDatabase database;
    private PlayerRecordManagerImp records;

    @BeforeEach
    void aWantedPlayerInTheTable() {
        jailing = Mockito.mock(JailingManager.class);
        Mockito.when(jailing.jailHistoryDtos()).thenReturn(List.of(jailed));
        CriminalRecordEntity row = new CriminalRecordEntity(Players.ALICE, 3, Times.T0);
        CriminalRecordMapper mapper = Mockito.mock(CriminalRecordMapper.class);
        Mockito.when(mapper.select(Players.ALICE)).thenReturn(Optional.of(row));
        Mockito.when(mapper.selectWanted()).thenReturn(List.of(row));
        database = Mockito.mock(HomelandDatabase.class);
        Mockito.when(database.query(Mockito.eq(CriminalRecordMapper.class), Mockito.any()))
                .thenAnswer(call -> CompletableFuture.completedFuture(
                        call.<Function<CriminalRecordMapper, ?>>getArgument(1).apply(mapper)));
        Mockito.when(database.query(Mockito.eq(WantedLevelHistoryMapper.class), Mockito.any()))
                .thenAnswer(_ -> CompletableFuture.completedFuture(List.of()));
        records = new PlayerRecordManagerImp(Mockito.mock(InvestigationManager.class), database, jailHistoryLoaded);
    }

    @Test
    @DisplayName("a record asked for before the jail history has loaded waits, and then holds it")
    void aRecordWaitsForTheJailHistory() {
        CompletableFuture<CriminalRecord> asked = records.getOrCreateCriminalRecord(Players.ALICE);
        Assertions.assertThat(asked).isNotDone();

        jailHistoryLoaded.complete(jailing);

        CriminalRecord record = asked.join();
        Assertions.assertThat(record.wantedLevel()).isEqualTo(3);
        Assertions.assertThat(record.jailHistory()).containsExactly(jailed);
    }

    @Test
    @DisplayName("the wanted records asked for before the jail history has loaded wait, and then hold it")
    void theWantedRecordsWaitForTheJailHistory() {
        CompletableFuture<List<CriminalRecord>> asked = records.findWantedCriminalRecords();
        Assertions.assertThat(asked).isNotDone();

        jailHistoryLoaded.complete(jailing);

        Assertions.assertThat(asked.join()).singleElement()
                .satisfies(record -> Assertions.assertThat(record.jailHistory()).containsExactly(jailed));
    }

    @Test
    @DisplayName("a record asked for before a boot that then fails is a failure, never a wait without end")
    void aFailedBootEndsTheWait() {
        CompletableFuture<CriminalRecord> asked = records.getOrCreateCriminalRecord(Players.ALICE);

        jailHistoryLoaded.completeExceptionally(new IllegalStateException("the boot failed"));

        Assertions.assertThat(asked).isCompletedExceptionally();
    }
}
