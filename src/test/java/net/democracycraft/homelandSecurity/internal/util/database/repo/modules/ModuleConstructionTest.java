package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FineDebtDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FugitiveStatusDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillPairDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerKillTotalDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.PlayerSettingsDaoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Proves the persistence modules are constructible outside a running server.
 * <p>
 * Each of these used to take the whole plugin and reach through it for one repository, which meant
 * none could exist without a live {@code JavaPlugin} and a connected database. They now take the
 * repository, and the generated repositories only store the {@code MySQLManager} handed to them, so
 * a null stands in for one here.
 * <p>
 * The point of this test is the seam, not the assertions: if these constructors ever go back to
 * taking the plugin, this stops compiling.
 */
class ModuleConstructionTest {

    @Test
    @DisplayName("the modules construct with no plugin and no server")
    void modulesConstructWithoutAPlugin() {
        assertThatCode(() -> {
            new FugitiveStatusModule(new FugitiveStatusDaoRepository(null));
            new FineDebtModule(new FineDebtDaoRepository(null));
            new PlayerSettingsModule(new PlayerSettingsDaoRepository(null));
            new PlayerKillsModule(new PlayerKillPairDaoRepository(null), new PlayerKillTotalDaoRepository(null));
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a missing dependency fails at construction, not on first use")
    void aMissingDependencyFailsAtConstruction() {
        // Reaching through the plugin meant a missing collaborator surfaced as an
        // IllegalStateException from an unrelated getter, at whatever later moment something first
        // needed it. Naming the dependency moves that to the point of wiring.
        assertThatNullPointerException()
                .isThrownBy(() -> new FugitiveStatusModule(null))
                .withMessageContaining("repository");
    }

    @Test
    void buildersStayPureStaticHelpers() {
        var status = FugitiveStatusModule.buildStatusEntry(
                ALICE, 1_234L, true);

        assertThat(status.getPlayerUniqueIdentifier())
                .isEqualTo(ALICE);
        assertThat(status.getTimeAsFugitive()).isEqualTo(1_234L);
        assertThat(status.isFugitive()).isTrue();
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
