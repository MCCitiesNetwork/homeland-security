package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveStatusEntity;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.PlayerKillPairEntity;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.PlayerKillTotalEntity;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PlayerSettingsEntity;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PlayerSettingsMapper;
import com.minecraftcitiesnetwork.homelandsecurity.jail.escape.FugitiveStatusModule;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.PlayerKillsModule;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PlayerSettingsModule;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The kill limit's counters, player settings and fugitive status in a real MySQL.
 * <p>
 * The kill counters decide who may still attack whom, and are loaded whole at boot, so a count or a
 * decay checkpoint that reads back wrong blocks somebody or frees them. Settings and fugitive status
 * are read one player at a time, and a player with no row must read as the default.
 */
@Testcontainers
class PlayerPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;
    private static PlayerKillsModule kills;
    private static PlayerSettingsModule settings;
    private static FugitiveStatusModule fugitives;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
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
        PlayerKillPairEntity pair = new PlayerKillPairEntity(Players.named("pair"), Players.ALICE, Players.BOB, 3, Times.T0);
        kills.savePair(pair).join();
        Assertions.assertThat(kills.loadAllPairs().join()).contains(pair);

        PlayerKillPairEntity decayed = new PlayerKillPairEntity(pair.pairUuid(), Players.ALICE, Players.BOB, 2, Times.T0 + 86_400_000L);
        kills.savePair(decayed).join();
        Assertions.assertThat(kills.loadAllPairs().join())
                .filteredOn(row -> row.pairUuid().equals(pair.pairUuid()))
                .containsExactly(decayed);

        kills.deletePair(decayed).join();
        Assertions.assertThat(kills.loadAllPairs().join()).noneMatch(row -> row.pairUuid().equals(pair.pairUuid()));
    }

    @Test
    @DisplayName("a kill total is stored exactly, saved again in place, and deleted")
    void aKillTotalRoundTrips() {
        UUID killer = Players.named("total-killer");
        PlayerKillTotalEntity total = new PlayerKillTotalEntity(killer, 7, Times.T0 + 5_000L);
        kills.saveTotal(total).join();
        Assertions.assertThat(kills.loadAllTotals().join()).contains(total);

        PlayerKillTotalEntity decayed = new PlayerKillTotalEntity(killer, 6, Times.T0 + 3_600_000L);
        kills.saveTotal(decayed).join();
        Assertions.assertThat(kills.loadAllTotals().join())
                .filteredOn(row -> row.killerUniqueIdentifier().equals(killer))
                .containsExactly(decayed);

        kills.deleteTotal(decayed).join();
        Assertions.assertThat(kills.loadAllTotals().join()).noneMatch(row -> row.killerUniqueIdentifier().equals(killer));
    }

    @Test
    @DisplayName("a sweep's deletes and saves land together, one batch per table")
    void aSweepWritesItsRowsAsABatch() {
        PlayerKillPairEntity doomedPair = new PlayerKillPairEntity(Players.named("doomed-pair"), Players.BOB, Players.ALICE, 1, Times.T0 + 11_000L);
        PlayerKillTotalEntity doomedTotal = new PlayerKillTotalEntity(Players.named("doomed-killer"), 1, Times.T0 + 12_000L);
        kills.savePair(doomedPair).join();
        kills.saveTotal(doomedTotal).join();

        PlayerKillPairEntity keptPair = new PlayerKillPairEntity(Players.named("kept-pair"), Players.ALICE, Players.named("victim"), 4, Times.T0 + 13_000L);
        PlayerKillTotalEntity keptTotal = new PlayerKillTotalEntity(Players.named("kept-killer"), 9, Times.T0 + 14_000L);
        kills.writePairs(List.of(doomedPair), List.of(keptPair)).join();
        kills.writeTotals(List.of(doomedTotal), List.of(keptTotal)).join();

        Assertions.assertThat(kills.loadAllPairs().join()).contains(keptPair).doesNotContain(doomedPair);
        Assertions.assertThat(kills.loadAllTotals().join()).contains(keptTotal).doesNotContain(doomedTotal);
    }

    @Test
    @DisplayName("a player with no settings row reads as the defaults, and a change keeps the other setting")
    void settingsDefaultAndChangeOneAtATime() {
        UUID player = Players.named("settings-player");
        Assertions.assertThat(settings.getOrCreateSettings(player).join())
                .isEqualTo(new PlayerSettingsEntity(player, true, false));

        settings.updateConsentToKills(player, true).join();
        settings.updatePerformanceMode(player, false).join();

        Assertions.assertThat(settings.getOrCreateSettings(player).join())
                .isEqualTo(new PlayerSettingsEntity(player, false, true));
    }

    @Test
    @DisplayName("two settings changed at the same moment are both kept")
    void twoSettingsChangedTogetherAreBothKept() {
        // The settings screen saves both at once. Each save used to read the row and write it back
        // whole, so both read the old row and whichever wrote last put the other's old value back:
        // the screen showed both changes and the table kept one, until the player came back. One
        // writer thread keeps the order, so one pass is the whole test, not a race probe.
        UUID player = Players.named("settings-both");
        CompletableFuture<Void> performance = settings.updatePerformanceMode(player, false);
        CompletableFuture<Void> consent = settings.updateConsentToKills(player, true);
        CompletableFuture.allOf(performance, consent).join();

        Assertions.assertThat(settings.getOrCreateSettings(player).join())
                .isEqualTo(new PlayerSettingsEntity(player, false, true));
    }

    @Test
    @DisplayName("a setting changed for a player with no row starts the other at its default")
    void aFirstChangeStartsTheOtherAtItsDefault() {
        // Read the row itself: getOrCreateSettings answers the same tuple for a player with no row, so
        // it cannot tell a written default from nothing written.
        UUID consenting = Players.named("settings-first-consent");
        settings.updateConsentToKills(consenting, false).join();
        Assertions.assertThat(database.query(PlayerSettingsMapper.class, mapper -> mapper.select(consenting)).join())
                .contains(new PlayerSettingsEntity(consenting, true, false));

        UUID rendering = Players.named("settings-first-performance");
        settings.updatePerformanceMode(rendering, true).join();
        Assertions.assertThat(database.query(PlayerSettingsMapper.class, mapper -> mapper.select(rendering)).join())
                .contains(new PlayerSettingsEntity(rendering, true, false));
    }

    @Test
    @DisplayName("a player with no fugitive row is not a fugitive, and one saved reads back exactly")
    void fugitiveStatusRoundTrips() {
        UUID player = Players.named("fugitive-player");
        Assertions.assertThat(fugitives.getOrCreateFugitiveStatus(player).join())
                .isEqualTo(new FugitiveStatusEntity(player, 0L, false));

        FugitiveStatusEntity atLarge = new FugitiveStatusEntity(player, 1_234_567L, true);
        fugitives.updateFugitiveStatus(atLarge).join();
        Assertions.assertThat(fugitives.getOrCreateFugitiveStatus(player).join()).isEqualTo(atLarge);

        FugitiveStatusEntity caught = new FugitiveStatusEntity(player, 0L, false);
        fugitives.updateFugitiveStatus(caught).join();
        Assertions.assertThat(fugitives.getOrCreateFugitiveStatus(player).join()).isEqualTo(caught);
    }
}
