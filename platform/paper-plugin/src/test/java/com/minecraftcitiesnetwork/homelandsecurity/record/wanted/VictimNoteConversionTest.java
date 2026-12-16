package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Giving a hand-filed point's victim their account, without a database. */
class VictimNoteConversionTest {

    @Test
    @DisplayName("a name whose row was written is converted, even when the records in memory could not be told of it")
    void aWrittenNameIsConvertedWhateverTheRecordsInMemorySay() {
        HomelandDatabase database = Mockito.mock(HomelandDatabase.class);
        Mockito.doReturn(CompletableFuture.completedFuture(List.of("Victim: Steve")))
                .when(database).query(Mockito.eq(WantedLevelHistoryMapper.class), Mockito.any());
        Mockito.doReturn(CompletableFuture.completedFuture(2))
                .when(database).write(Mockito.eq(WantedLevelHistoryMapper.class), Mockito.any());
        VictimNoteConversion conversion = new VictimNoteConversion(database,
                _ -> CompletableFuture.completedFuture(Optional.of(Players.BOB)),
                _ -> {
                    // As the scheduler refuses a task once the plugin has stopped.
                    throw new IllegalStateException("Plugin attempted to register task while disabled");
                },
                Loggers.quiet("VictimNoteConversionTest"));

        VictimNoteConversion.Result result = conversion.run().join();

        Assertions.assertThat(result.converted()).containsExactly("Steve");
        Assertions.assertThat(result.failed()).as("its row was written: nothing to try again").isEmpty();
    }
}
