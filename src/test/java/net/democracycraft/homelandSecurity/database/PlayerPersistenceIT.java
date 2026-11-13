package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Times.T0;
import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FugitiveStatusRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillPairRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillTotalRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerSettingsRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.FugitiveStatusModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.PlayerKillsModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.PlayerSettingsModule;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The kill limit's counters, player settings and fugitive status in a real MySQL.
 * <p>
 * The kill counters decide who may still attack whom, and are loaded whole at boot, so a count or a
 * decay checkpoint that reads back wrong blocks somebody or frees them. Settings and fugitive status
 * are read one player at a time, and a player with no row must read as the default.
 */
@Testcontainers(disabledWithoutDocker = true)
class PlayerPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static HomelandDatabase database;
    private static PlayerKillsModule kills;
    private static PlayerSettingsModule settings;
    private static FugitiveStatusModule fugitives;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
        kills = new PlayerKillsModule(database);
        settings = new PlayerSettingsModule(database);
        fugitives = new FugitiveStatusModule(database);
    }

    @AfterAll
    static void disconnect() {
        database.close();
    }

    @Test
    @DisplayName("a kill pair is stored exactly, saved again in place, and deleted")
    void aKillPairRoundTrips() {
        PlayerKillPairRow pair = new PlayerKillPairRow(named("pair"), ALICE, BOB, 3, T0);
        kills.savePair(pair).join();
        assertThat(kills.loadAllPairs().join()).contains(pair);

        PlayerKillPairRow decayed = new PlayerKillPairRow(pair.pairUuid(), ALICE, BOB, 2, T0 + 86_400_000L);
        kills.savePair(decayed).join();
        assertThat(kills.loadAllPairs().join())
                .filteredOn(row -> row.pairUuid().equals(pair.pairUuid()))
                .containsExactly(decayed);

        kills.deletePair(decayed).join();
        assertThat(kills.loadAllPairs().join()).noneMatch(row -> row.pairUuid().equals(pair.pairUuid()));
    }

    @Test
    @DisplayName("a kill total is stored exactly, saved again in place, and deleted")
    void aKillTotalRoundTrips() {
        UUID killer = named("total-killer");
        PlayerKillTotalRow total = new PlayerKillTotalRow(killer, 7, T0 + 5_000L);
        kills.saveTotal(total).join();
        assertThat(kills.loadAllTotals().join()).contains(total);

        PlayerKillTotalRow decayed = new PlayerKillTotalRow(killer, 6, T0 + 3_600_000L);
        kills.saveTotal(decayed).join();
        assertThat(kills.loadAllTotals().join())
                .filteredOn(row -> row.killerUniqueIdentifier().equals(killer))
                .containsExactly(decayed);

        kills.deleteTotal(decayed).join();
        assertThat(kills.loadAllTotals().join()).noneMatch(row -> row.killerUniqueIdentifier().equals(killer));
    }

    @Test
    @DisplayName("a sweep's deletes and saves land together, one batch per table")
    void aSweepWritesItsRowsAsABatch() {
        PlayerKillPairRow doomedPair = new PlayerKillPairRow(named("doomed-pair"), BOB, ALICE, 1, T0 + 11_000L);
        PlayerKillTotalRow doomedTotal = new PlayerKillTotalRow(named("doomed-killer"), 1, T0 + 12_000L);
        kills.savePair(doomedPair).join();
        kills.saveTotal(doomedTotal).join();

        PlayerKillPairRow keptPair = new PlayerKillPairRow(named("kept-pair"), ALICE, named("victim"), 4, T0 + 13_000L);
        PlayerKillTotalRow keptTotal = new PlayerKillTotalRow(named("kept-killer"), 9, T0 + 14_000L);
        kills.writePairs(List.of(doomedPair), List.of(keptPair)).join();
        kills.writeTotals(List.of(doomedTotal), List.of(keptTotal)).join();

        assertThat(kills.loadAllPairs().join()).contains(keptPair).doesNotContain(doomedPair);
        assertThat(kills.loadAllTotals().join()).contains(keptTotal).doesNotContain(doomedTotal);
    }

    @Test
    @DisplayName("a player with no settings row reads as the defaults, and a change keeps the other setting")
    void settingsDefaultAndChangeOneAtATime() {
        UUID player = named("settings-player");
        assertThat(settings.getOrCreateSettings(player).join())
                .isEqualTo(new PlayerSettingsRow(player, true, false));

        settings.updateConsentToKills(player, true).join();
        settings.updatePerformanceMode(player, false).join();

        assertThat(settings.getOrCreateSettings(player).join())
                .isEqualTo(new PlayerSettingsRow(player, false, true));
    }

    @Test
    @DisplayName("a player with no fugitive row is not a fugitive, and one saved reads back exactly")
    void fugitiveStatusRoundTrips() {
        UUID player = named("fugitive-player");
        assertThat(fugitives.getOrCreateFugitiveStatus(player).join())
                .isEqualTo(new FugitiveStatusRow(player, 0L, false));

        FugitiveStatusRow atLarge = new FugitiveStatusRow(player, 1_234_567L, true);
        fugitives.updateFugitiveStatus(atLarge).join();
        assertThat(fugitives.getOrCreateFugitiveStatus(player).join()).isEqualTo(atLarge);

        FugitiveStatusRow caught = new FugitiveStatusRow(player, 0L, false);
        fugitives.updateFugitiveStatus(caught).join();
        assertThat(fugitives.getOrCreateFugitiveStatus(player).join()).isEqualTo(caught);
    }
}
