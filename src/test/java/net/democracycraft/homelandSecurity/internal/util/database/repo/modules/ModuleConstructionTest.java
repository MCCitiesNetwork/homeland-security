package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.mock;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The persistence modules take the database and nothing else, so they construct outside a running
 * server, with a mock standing in for the database.
 */
class ModuleConstructionTest {

    @Test
    @DisplayName("the modules construct with no plugin and no server")
    void modulesConstructWithoutAPlugin() {
        assertThatCode(() -> {
            HomelandDatabase database = mock(HomelandDatabase.class);
            new FugitiveStatusModule(database);
            new FineDebtModule(database);
            new PlayerSettingsModule(database);
            new PlayerKillsModule(database);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a missing dependency fails at construction, not on first use")
    void aMissingDependencyFailsAtConstruction() {
        assertThatNullPointerException()
                .isThrownBy(() -> new FugitiveStatusModule(null))
                .withMessageContaining("database");
    }

    @Test
    @DisplayName("a fine debt survives the round trip through its row, field for field")
    void aFineDebtSurvivesTheRoundTrip() {
        // Every field distinct, and the times far from zero and now: two transposed arguments must
        // not be able to pass.
        FineDebt debt = new FineDebt(
                named("debt"), ALICE, "4021", named("jailing"), "Murder of Steve",
                80_011L, 30_022L, 5_033L, 1_712_345_678_000L, 1_712_345_999_000L, 7, 12_044L);

        assertThat(FineDebtModule.fromRow(FineDebtModule.toRow(debt))).isEqualTo(debt);
    }
}
