package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class JailHistoryMenuActorsTest {

    private static JailHistoryDto jailing(String name, String actor) {
        return History.jail(Players.named(name), Players.ALICE, JailHistoryDto.JailHistoryType.JAIL, 1_000L, actor, "arrest",
                "jail-a", 600_000L, null, null, null, null);
    }

    @Test
    @DisplayName("an event with no officer is left out of the lookup, and the others are still asked for")
    void anEventWithNoOfficerNamesNobody() {
        List<JailHistoryDto> history = List.of(
                jailing("first", "player:Officer"),
                jailing("old-row", null),
                jailing("third", "system:custody"));

        Assertions.assertThat(JailHistoryMenu.actorsOf(history)).containsExactly("player:Officer", "system:custody");
    }

    @Test
    @DisplayName("a lone event with no officer asks for nobody")
    void aLoneEventWithNoOfficerAsksForNobody() {
        Assertions.assertThat(JailHistoryMenu.actorsOf(List.of(jailing("old-row", null)))).isEmpty();
    }

    @Test
    @DisplayName("an event with no officer shows the missing-value text, and one with an officer shows the name")
    void anEventWithNoOfficerShowsTheMissingText() {
        Assertions.assertThat(JailHistoryMenu.actorText(jailing("old-row", null), Map.of(), "unknown")).isEqualTo("unknown");
        Assertions.assertThat(JailHistoryMenu.actorText(jailing("named", "player:Officer"), Map.of(), "unknown"))
                .as("the audit trail's player: prefix is not shown")
                .isEqualTo("Officer");
    }
}
