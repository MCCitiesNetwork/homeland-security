package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

class WantedHistoryActorsTest {

    private static WantedLevelHistoryEntryDto point(String name, String actor) {
        return History.entry(Players.named(name), Players.ALICE, 1_000L, 0, 1, actor, "Robbery", null, null, null, null,
                OptionalLong.empty());
    }

    @Test
    @DisplayName("a point filed with no actor is left out of the lookup, and the others are still asked for")
    void aPointWithNoActorNamesNobody() {
        List<WantedLevelHistoryEntryDto> points = List.of(
                point("first", "player:Officer"),
                point("old-row", null),
                point("third", "system:case-solved"));

        Assertions.assertThat(WantedLevelHistoryMenu.actorsOf(points)).containsExactly("player:Officer", "system:case-solved");
    }

    @Test
    @DisplayName("a point filed with no actor shows the none text for its officer, and one with an actor shows the name")
    void aPointWithNoActorShowsTheNoneText() {
        Assertions.assertThat(WantedEntryPlaceholders.officer(point("old-row", null), Map.of(), "none")).isEqualTo("none");
        Assertions.assertThat(WantedEntryPlaceholders.officer(point("named", "player:Officer"), Map.of(), "none"))
                .as("the audit trail's player: prefix is not shown")
                .isEqualTo("Officer");
    }
}
