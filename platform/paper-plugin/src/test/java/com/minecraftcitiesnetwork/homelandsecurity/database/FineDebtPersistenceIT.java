package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebt;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtMapper;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtEntity;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebtModule;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Fine debts in a real MySQL.
 * <p>
 * The unsettled debts are the only ones the plugin loads, and they are found by filtering on a
 * BOOLEAN column - the first query in the plugin to do that. Whether the driver binds a Java boolean
 * so that it matches is a question only a real database answers; wrong, and every debt is forgotten
 * at each restart, or every settled one is collected again.
 */
@Testcontainers
class FineDebtPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;
    private static FineDebtModule debts;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
        debts = new FineDebtModule(database);
    }

    @AfterAll
    static void disconnect() {
        database.close();
    }

    @Test
    @DisplayName("only unsettled debts load, and a settled one never does")
    void onlyUnsettledDebtsLoad() {
        FineDebt open = debt("open-debt", Players.ALICE, Players.named("open-jailing"), false, OptionalLong.empty());
        FineDebt settled = debt("settled-debt", Players.ALICE, Players.named("settled-jailing"), true, OptionalLong.of(Times.T0 + 90_000));
        debts.save(open).join();
        debts.save(settled).join();

        List<UUID> loaded = debts.loadUnsettled().join().stream().map(FineDebt::debtUuid).toList();

        Assertions.assertThat(loaded).contains(open.debtUuid()).doesNotContain(settled.debtUuid());
    }

    @Test
    @DisplayName("a debt is stored exactly, cents and all, and saving it again replaces the row")
    void aDebtRoundTripsAndUpdatesInPlace() {
        UUID jailing = Players.named("round-trip-jailing");
        FineDebt levied = new FineDebt(Players.named("round-trip-debt"), Players.BOB, "4021", Optional.of(jailing),
                Optional.of("Murder of Steve"), 80_011L, 0L, 0L, Times.T0, OptionalLong.empty(), 0, OptionalLong.empty());
        debts.save(levied).join();
        FineDebt paid = levied.withPending(30_022L).withPayment(30_022L, Times.T0 + 5_000).withRefund(1_033L);
        debts.save(paid).join();

        Assertions.assertThat(debts.loadByJailing(jailing).join()).containsExactly(paid);
    }

    @Test
    @DisplayName("what a debt was not given is stored as NULL, and what it was given as itself")
    void emptyIsStoredAsNull() {
        FineDebt bare = new FineDebt(Players.named("bare-debt"), Players.ALICE, "4021", Optional.empty(), Optional.empty(),
                12_034L, 0L, 0L, Times.T0 + 11_000, OptionalLong.empty(), 0, OptionalLong.empty());
        UUID jailing = Players.named("stored-jailing");
        FineDebt full = new FineDebt(Players.named("full-debt"), Players.BOB, "4021", Optional.of(jailing), Optional.of("Arson"),
                45_067L, 7_011L, 3L, Times.T0 + 13_000, OptionalLong.empty(), 4, OptionalLong.of(9_022L));
        debts.save(bare).join();
        debts.save(full).join();

        FineDebtEntity bareRow = unsettledRow(bare.debtUuid());
        Assertions.assertThat(bareRow.jailChangeUuid()).isNull();
        Assertions.assertThat(bareRow.reason()).isNull();
        Assertions.assertThat(bareRow.settledAtEpochMs()).isNull();
        Assertions.assertThat(bareRow.pendingAttemptCents()).isNull();
        FineDebtEntity fullRow = unsettledRow(full.debtUuid());
        Assertions.assertThat(fullRow.jailChangeUuid()).isEqualTo(jailing);
        Assertions.assertThat(fullRow.reason()).isEqualTo("Arson");
        Assertions.assertThat(fullRow.settledAtEpochMs()).isNull();
        Assertions.assertThat(fullRow.pendingAttemptCents()).isEqualTo(9_022L);
        Assertions.assertThat(fullRow.amountCents()).isEqualTo(45_067L);

        debts.save(full.withPayment(9_022L, Times.T0 + 14_000).forgiven(Times.T0 + 15_000)).join();
        Assertions.assertThat(database.query(FineDebtMapper.class, mapper -> mapper.selectByJailing(jailing)).join())
                .singleElement().satisfies(row -> {
                    Assertions.assertThat(row.settledAtEpochMs()).isEqualTo(Times.T0 + 15_000L);
                    Assertions.assertThat(row.pendingAttemptCents()).isNull();
                });
    }

    private static FineDebtEntity unsettledRow(UUID debtUuid) {
        return database.query(FineDebtMapper.class, FineDebtMapper::selectUnsettled).join().stream()
                .filter(row -> row.debtUuid().equals(debtUuid)).findFirst().orElseThrow();
    }

    private static FineDebt debt(String name, UUID debtor, UUID jailing, boolean settled, OptionalLong settledAt) {
        return new FineDebt(Players.named(name), debtor, "4021", Optional.of(jailing), Optional.of("Trespass"),
                50_000L, settled ? 50_000L : 10_000L, 0L, Times.T0, settledAt, 1, OptionalLong.empty());
    }
}
