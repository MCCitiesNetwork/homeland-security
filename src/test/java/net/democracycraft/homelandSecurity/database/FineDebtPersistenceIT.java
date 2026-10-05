package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.PluginStub;
import net.democracycraft.homelandSecurity.internal.gameplay.debt.FineDebt;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.FineDebtModule;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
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
@Testcontainers(disabledWithoutDocker = true)
class FineDebtPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long T0 = 1_712_345_678_000L;

    private static FineDebtModule debts;

    @BeforeAll
    static void createTables() {
        JavaPlugin stub = PluginStub.create();
        MySQLManager manager = MySQLManager.create(
                stub,
                MYSQL.getHost(),
                MYSQL.getFirstMappedPort(),
                MYSQL.getDatabaseName(),
                MYSQL.getUsername(),
                MYSQL.getPassword(),
                false);
        manager.connect();

        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getMySQLManager()).thenReturn(manager);
        when(plugin.getComponentLogger()).thenReturn(ComponentLogger.logger("HomelandSecurityTest"));

        DatabaseBootstrap bootstrap = new DatabaseBootstrap(plugin);
        bootstrap.loadTables().join();
        debts = new FineDebtModule(bootstrap.getFineDebtDaoRepository());
    }

    @Test
    @DisplayName("only unsettled debts load, and a settled one never does")
    void onlyUnsettledDebtsLoad() {
        FineDebt open = debt("open-debt", ALICE, named("open-jailing"), false, null);
        FineDebt settled = debt("settled-debt", ALICE, named("settled-jailing"), true, T0 + 90_000);
        debts.save(open).join();
        debts.save(settled).join();

        List<UUID> loaded = debts.loadUnsettled().join().stream().map(FineDebt::debtUuid).toList();

        assertThat(loaded).contains(open.debtUuid()).doesNotContain(settled.debtUuid());
    }

    @Test
    @DisplayName("a debt is stored exactly, cents and all, and saving it again replaces the row")
    void aDebtRoundTripsAndUpdatesInPlace() {
        UUID jailing = named("round-trip-jailing");
        FineDebt levied = new FineDebt(named("round-trip-debt"), BOB, "4021", jailing, "Murder of Steve",
                80_011L, 0L, 0L, T0, null, 0, null);
        debts.save(levied).join();
        FineDebt paid = levied.withPending(30_022L).withPayment(30_022L, T0 + 5_000).withRefund(1_033L);
        debts.save(paid).join();

        assertThat(debts.loadByJailing(jailing).join()).containsExactly(paid);
    }

    private static FineDebt debt(String name, UUID debtor, UUID jailing, boolean settled, Long settledAt) {
        return new FineDebt(named(name), debtor, "4021", jailing, "Trespass",
                50_000L, settled ? 50_000L : 10_000L, 0L, T0, settledAt, 1, null);
    }
}
