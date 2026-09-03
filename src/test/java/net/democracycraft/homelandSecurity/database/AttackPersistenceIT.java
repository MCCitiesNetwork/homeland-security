package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.fixtures.PluginStub;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDaoImpl;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDaoRepository;
import net.democracycraft.homelandSecurity.internal.util.database.entity.fragments.InvestigationDaoImpl;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Writes a row to a real MySQL and reads it back.
 * <p>
 * {@link net.democracycraft.homelandSecurity.internal.util.database.repo.modules.AttackRowMapperTest}
 * already covers the mapping without a database, and catches a transposed constructor argument far
 * faster. What only a real database can answer is whether the generated DDL is valid MySQL at all,
 * and whether a column's declared type and length actually hold the values written to it - a
 * {@code DOUBLE} that silently rounds, or a {@code VARCHAR} that truncates a UUID, looks perfect in
 * a pure round trip.
 * <p>
 * Deliberately one table rather than twenty-two. The repositories are generated from one template,
 * so covering every table tests a code generator.
 */
@Testcontainers(disabledWithoutDocker = true)
class AttackPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static DatabaseBootstrap bootstrap;
    private static AttacksTableDaoRepository repository;

    @BeforeAll
    static void createEverySchemaTable() {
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

        // DatabaseBootstrap wants the plugin only for the manager and a logger.
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getMySQLManager()).thenReturn(manager);
        when(plugin.getComponentLogger()).thenReturn(ComponentLogger.logger("HomelandSecurityTest"));

        bootstrap = new DatabaseBootstrap(plugin);
        // Every future here completes on the calling thread; see PluginStub.
        bootstrap.loadTables().join();
        repository = bootstrap.getAttacksTableDaoRepository();
    }

    /**
     * An attack belongs to a case. The foreign key means one cannot be stored without its parent, so
     * every test that writes an attack has to open a case for it first - exactly as the plugin does.
     */
    private static UUID openCase() {
        UUID investigationId = UUID.randomUUID();
        bootstrap.getInvestigationDaoRepository().saveAsync(InvestigationDaoImpl.builder()
                .uniqueIdentifier(investigationId)
                .titlePlainText("Test case")
                .status("OPEN")
                .createdAtEpochMs(1_735_689_600_000L)
                .investigationType("MURDER")
                .build()).join();
        return investigationId;
    }

    @Test
    @DisplayName("an attack cannot be stored without a case to belong to")
    void anAttackCannotBeOrphaned() {
        // The foreign key is the only thing preventing an attack row that no case will ever load,
        // and it is declared in an annotation nobody reads twice. This is what proves it is real.
        assertThatThrownBy(() -> repository.saveAsync(AttacksTableDaoImpl.builder()
                .uniqueIdentifier(UUID.randomUUID())
                .investigationUniqueIdentifier(UUID.randomUUID())
                .damageType("ENTITY")
                .timestampEpochMs(1L)
                .victimUniqueIdentifier(BOB)
                .world(OVERWORLD.toString())
                .x(0).y(0).z(0)
                .wasHit(true)
                .damage(1.0)
                .wasLethal(false)
                .damagerEntityType("ZOMBIE")
                .build()).join())
                .hasRootCauseInstanceOf(java.sql.SQLIntegrityConstraintViolationException.class);
    }

    @Test
    @DisplayName("every table is created, in an order the foreign keys accept")
    void everyTableIsCreatedInAnOrderTheForeignKeysAccept() {
        // loadTables chains 22 creations in a hand-maintained order, and MySQL refuses a foreign key
        // whose parent table does not exist yet. Nothing but a real database can say whether that
        // order is right, and getting it wrong stops the plugin on a fresh install only - never on
        // the developer's machine, where the tables are already there.
        //
        // This test found the order matters: creating `attacks` alone fails, because it references
        // `investigations`.
        assertThatCode(() -> bootstrap.loadTables().join()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("the generated DDL is valid MySQL")
    void theGeneratedDdlIsValidMySql() {
        // The whole reason an embedded database cannot stand in: this DDL is MySQL-specific, so the
        // only way to know it parses is to hand it to MySQL.
        assertThatCode(() -> repository.createTableIfNotExistsAsync().join()).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("an attack row survives a real save and load")
    void anAttackRowSurvivesTheDatabase() {
        UUID attackId = UUID.randomUUID();
        UUID investigationId = openCase();

        AttacksTableDaoImpl row = AttacksTableDaoImpl.builder()
                .uniqueIdentifier(attackId)
                .investigationUniqueIdentifier(investigationId)
                .damageType("WEAPON")
                .timestampEpochMs(1_735_689_601_000L)
                .victimUniqueIdentifier(BOB)
                .world(OVERWORLD.toString())
                .x(128.5)
                .y(64.25)
                .z(-256.75)
                .wasHit(true)
                .damage(4.25)
                .wasLethal(true)
                .attackerUniqueIdentifier(ALICE)
                .weaponBytes(new byte[]{10, 20, 30})
                .build();

        repository.saveAsync(row).join();

        List<? extends AttacksTableDao> found =
                repository.findByColumnAsync("unique_identifier", attackId).join();

        assertThat(found).hasSize(1);
        AttacksTableDao read = found.get(0);

        // Distinct values throughout, so a column mapped to the wrong one cannot pass.
        assertThat(read.getUniqueIdentifier()).isEqualTo(attackId);
        assertThat(read.getInvestigationUniqueIdentifier()).isEqualTo(investigationId);
        assertThat(read.getAttackerUniqueIdentifier()).as("attacker").isEqualTo(ALICE);
        assertThat(read.getVictimUniqueIdentifier()).as("victim").isEqualTo(BOB);
        assertThat(read.getWorld()).isEqualTo(OVERWORLD.toString());
        assertThat(read.wasHit()).isTrue();
        assertThat(read.wasLethal()).isTrue();
        assertThat(read.getWeaponBytes()).isEqualTo(new byte[]{10, 20, 30});
    }

    @Test
    @DisplayName("a timestamp is not truncated by its column type")
    void aTimestampIsNotTruncated() {
        // BIGINT, not INT. An epoch in milliseconds passed 2^31 in 1970, so an INT column would
        // wrap every timestamp written to it - and a pure round trip through the mapper would still
        // pass, because it never touches the column.
        UUID attackId = UUID.randomUUID();
        long farFuture = 4_102_444_800_000L; // 2100-01-01

        repository.saveAsync(AttacksTableDaoImpl.builder()
                .uniqueIdentifier(attackId)
                .investigationUniqueIdentifier(openCase())
                .damageType("ENTITY")
                .timestampEpochMs(farFuture)
                .victimUniqueIdentifier(BOB)
                .world(OVERWORLD.toString())
                .x(0).y(0).z(0)
                .wasHit(true)
                .damage(1.0)
                .wasLethal(false)
                .damagerEntityType("ZOMBIE")
                .build()).join();

        List<? extends AttacksTableDao> found =
                repository.findByColumnAsync("unique_identifier", attackId).join();

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getTimestampEpochMs()).isEqualTo(farFuture);
    }

    @Test
    @DisplayName("coordinates keep their precision")
    void coordinatesKeepTheirPrecision() {
        // A FLOAT column would lose these; a DOUBLE keeps them. Which one the DDL emits is not
        // visible from anywhere except a real database.
        UUID attackId = UUID.randomUUID();

        repository.saveAsync(AttacksTableDaoImpl.builder()
                .uniqueIdentifier(attackId)
                .investigationUniqueIdentifier(openCase())
                .damageType("ENTITY")
                .timestampEpochMs(1L)
                .victimUniqueIdentifier(BOB)
                .world(OVERWORLD.toString())
                .x(1234567.123456)
                .y(-64.0625)
                .z(-7654321.654321)
                .wasHit(true)
                .damage(0.5)
                .wasLethal(false)
                .damagerEntityType("ZOMBIE")
                .build()).join();

        AttacksTableDao read = repository.findByColumnAsync("unique_identifier", attackId).join().get(0);

        assertThat(read.getX()).isEqualTo(1234567.123456);
        assertThat(read.getY()).isEqualTo(-64.0625);
        assertThat(read.getZ()).isEqualTo(-7654321.654321);
    }
}
