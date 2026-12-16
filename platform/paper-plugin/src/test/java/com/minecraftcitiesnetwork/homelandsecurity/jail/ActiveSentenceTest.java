package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

/**
 * What an active sentence writes back: the same columns, with a column that was empty still empty.
 */
class ActiveSentenceTest {

    private static final UUID CHANGE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID CRIMINAL = UUID.fromString("00000000-0000-0000-0000-0000000000b2");

    private static JailHistoryEntity row(Long sentenceLengthMs, Long remainingMs, Long checkpoint, Boolean serving) {
        return new JailHistoryEntity(CHANGE, CRIMINAL, "JAIL", 1_700_000_000_000L, "actor", "reason", "jail-1",
                sentenceLengthMs, null, "note", remainingMs, checkpoint, serving);
    }

    @Test
    @DisplayName("a row with no clock reads as empty and writes back the same NULLs")
    void emptyColumnsStayEmpty() {
        ActiveSentence sentence = new ActiveSentence(row(null, null, null, null));

        Assertions.assertThat(sentence.sentenceLengthMs()).isEmpty();
        Assertions.assertThat(sentence.remainingMs()).isEmpty();
        Assertions.assertThat(sentence.checkpointAtEpochMs()).isEmpty();
        Assertions.assertThat(sentence.serving()).isFalse();

        JailHistoryEntity written = sentence.toRow();
        Assertions.assertThat(written.sentenceLengthMs()).isNull();
        Assertions.assertThat(written.remainingMs()).isNull();
        Assertions.assertThat(written.checkpointAtEpochMs()).isNull();
        Assertions.assertThat(written.serving()).isNull();
    }

    @Test
    @DisplayName("clearing a column writes NULL and setting one writes its value")
    void clearedColumnsWriteNull() {
        ActiveSentence sentence = new ActiveSentence(row(5_000L, 4_000L, 3_000L, true));

        Assertions.assertThat(sentence.serving()).isTrue();

        sentence.clearReason();
        sentence.clearSentenceLengthMs();
        sentence.setRemainingMs(0L);
        sentence.setCheckpointAtEpochMs(9_000L);
        sentence.setServing(false);

        JailHistoryEntity written = sentence.toRow();
        Assertions.assertThat(written.reason()).isNull();
        Assertions.assertThat(written.sentenceLengthMs()).isNull();
        Assertions.assertThat(written.remainingMs()).isEqualTo(0L);
        Assertions.assertThat(written.checkpointAtEpochMs()).isEqualTo(9_000L);
        Assertions.assertThat(written.serving()).isFalse();
        Assertions.assertThat(written.jailRegionIdentifier()).isEqualTo("jail-1");
        Assertions.assertThat(written.metadata()).isEqualTo("note");
    }
}
