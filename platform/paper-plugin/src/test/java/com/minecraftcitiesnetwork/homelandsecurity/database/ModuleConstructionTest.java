package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebt;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtModule;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveStatusModule;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.PlayerKillsModule;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PlayerSettingsModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalLong;

/**
 * The persistence modules take the database and nothing else, so they construct outside a running
 * server, with a mock standing in for the database.
 */
class ModuleConstructionTest {

    @Test
    @DisplayName("the modules construct with no plugin and no server")
    void modulesConstructWithoutAPlugin() {
        Assertions.assertThatCode(() -> {
            HomelandDatabase database = Mockito.mock(HomelandDatabase.class);
            new FugitiveStatusModule(database);
            new FineDebtModule(database);
            new PlayerSettingsModule(database);
            new PlayerKillsModule(database);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a missing dependency fails at construction, not on first use")
    void aMissingDependencyFailsAtConstruction() {
        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> new FugitiveStatusModule(null))
                .withMessageContaining("database");
    }

    @Test
    @DisplayName("a fine debt survives the round trip through its row, field for field")
    void aFineDebtSurvivesTheRoundTrip() {
        // Every field distinct, and the times far from zero and now: two transposed arguments must
        // not be able to pass.
        FineDebt debt = new FineDebt(
                Players.named("debt"), Players.ALICE, "4021", Optional.of(Players.named("jailing")),
                Optional.of("Murder of Steve"), 80_011L, 30_022L, 5_033L, 1_712_345_678_000L,
                OptionalLong.of(1_712_345_999_000L), 7, OptionalLong.of(12_044L));

        Assertions.assertThat(FineDebtModule.fromRow(FineDebtModule.toRow(debt))).isEqualTo(debt);
    }
}
