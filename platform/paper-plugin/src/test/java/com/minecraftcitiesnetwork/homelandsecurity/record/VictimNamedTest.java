package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.VictimNoteConversion;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelManager;


/** A record already in memory catching up with a victim the table was just given. */
class VictimNamedTest {

    private static final long T0 = 1_735_689_600_000L;

    @Test
    @DisplayName("a point read before the conversion learns its victim, and keeps the name it was filed with")
    void aLoadedPointLearnsItsVictim() {
        WantedLevelHistoryEntryDto robbery = point("robbery", "Victim: Steve", 0, 1);
        WantedLevelHistoryEntryDto assault = point("assault", "Victim: Alex", 1, 2);
        WantedLevelHistoryEntryDto noted = point("noted", "Seen on camera", 2, 3);
        WantedLevelManager wanted = new WantedLevelManager(Players.ALICE, 3, List.of(robbery, assault, noted));

        wanted.victimNamed(new VictimNoteConversion.Converted("victim: steve", "Steve", Players.BOB));

        List<WantedLevelHistoryEntryDto> history = List.copyOf(wanted.wantedLevelHistory());
        Assertions.assertThat(history.get(0).victimUniqueIdentifier()).as("matched as the table matches it, whatever the case").contains(Players.BOB);
        Assertions.assertThat(history.get(0).metadata()).as("the name as it was filed is kept beside the account, without its label").contains("Steve");
        Assertions.assertThat(history.get(0).changeUuid()).as("the same point, not a new one").isEqualTo(robbery.changeUuid());
        Assertions.assertThat(history.get(0).sentenceMinutes()).isEqualTo(robbery.sentenceMinutes());
        Assertions.assertThat(history.get(1)).as("another victim's point is left alone").isEqualTo(assault);
        Assertions.assertThat(history.get(2)).isEqualTo(noted);
        Assertions.assertThat(wanted.wantedLevel()).as("nothing was filed or taken off").isEqualTo(3);
    }

    private static WantedLevelHistoryEntryDto point(String name, String note, int from, int to) {
        return History.entry(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), Players.ALICE,
                T0 + to * 1_001L, from, to, "player:Officer", name, null, note, 5 + to, null, OptionalLong.of(100L * to));
    }
}
