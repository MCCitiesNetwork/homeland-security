package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Times.T0;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CorpseClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.DetectiveMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.DetectiveRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FightMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.FightRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ItemClueMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.ItemClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.MurderInvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.MurderInvestigationRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerCorpseClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.TameableCorpseClueRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationSaveModule;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationDtoBuilder;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The boot loads each case table in one query, whatever the number of cases.
 * <p>
 * Production had 12,942 murder cases when the load still asked for each case's rows one case at a
 * time: about 116,000 queries at every boot, each DemocracyLib query its own scheduler thread. This
 * seeds a few hundred cases, runs the load the plugin runs, and counts the queries that reach the
 * database. Go back to a query per case and the count is in the hundreds.
 */
@Testcontainers(disabledWithoutDocker = true)
class BootLoadQueryCountIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final int CASES = 300;
    private static final int ATTACKS_PER_CASE = 3;

    private static HomelandDatabase database;
    /** The murder cases the boot loads: every one seeded but the voided one. */
    private static final List<UUID> MURDERS = new ArrayList<>();
    /** Where each case was seeded, which decides its values; voiding one shifts the list. */
    private static final Map<UUID, Integer> SEEDED_AT = new HashMap<>();
    private static UUID notAMurder;
    /** A murder case voided whole, which the boot must leave out. */
    private static UUID voidedCase;
    /** A murder case with only a charge voided, which the boot still loads. */
    private static UUID chargeVoidedCase;

    @BeforeAll
    static void seed() {
        database = TestDatabases.withTables(MYSQL);

        List<InvestigationRow> investigations = new ArrayList<>();
        List<MurderInvestigationRow> murders = new ArrayList<>();
        List<FightRow> fights = new ArrayList<>();
        List<AttackRow> attacks = new ArrayList<>();
        List<PlayerCorpseClueRow> players = new ArrayList<>();
        List<TameableCorpseClueRow> pets = new ArrayList<>();
        List<ItemClueRow> items = new ArrayList<>();
        List<DetectiveRow> detectives = new ArrayList<>();

        for (int i = 0; i < CASES; i++) {
            UUID id = UUID.randomUUID();
            MURDERS.add(id);
            SEEDED_AT.put(id, i);
            long at = T0 + i * 60_000L;
            investigations.add(new InvestigationRow("Case " + i, "OPEN", at, "MURDER", id));
            murders.add(new MurderInvestigationRow(id, i % 2 == 0, id, "MELEE"));
            fights.add(new FightRow(id, UUID.randomUUID(), at - 30_000L, at));
            for (int a = 0; a < ATTACKS_PER_CASE; a++) {
                attacks.add(new AttackRow(UUID.randomUUID(), id, "ENTITY", at - 1_000L * a, UUID.randomUUID(),
                        OVERWORLD, i, a, -i, true, 2.5, a == 0, null, "ZOMBIE",
                        null, null, null, null, null));
            }
            if (i % 3 == 0) {
                pets.add(new TameableCorpseClueRow("corpse", "homelandsecurity", "Rex", "A dog", id,
                        UUID.randomUUID(), "TAMEABLE_CORPSE", OVERWORLD, i, 64, -i, 0f, 0f, null, at,
                        UUID.randomUUID(), "WOLF", UUID.randomUUID(), "Rex", "RED"));
            } else {
                players.add(new PlayerCorpseClueRow("corpse", "homelandsecurity", "Bob", "A body", id,
                        UUID.randomUUID(), "PLAYER_CORPSE", OVERWORLD, i, 64, -i, 0f, 0f, UUID.randomUUID(),
                        at, "skin-" + i, "signature-" + i));
            }
            items.add(new ItemClueRow("item", "homelandsecurity", "Knife", "Bloody", id, UUID.randomUUID(),
                    "ITEM", OVERWORLD, i, 65, -i, 0f, 0f, UUID.randomUUID(), new byte[]{(byte) i, 7}));
            detectives.add(new DetectiveRow(UUID.randomUUID(), id, UUID.randomUUID(), i));
        }

        // A case of another type, with rows of its own, which the murder load must not pick up.
        notAMurder = UUID.randomUUID();
        investigations.add(new InvestigationRow("Not a murder", "OPEN", T0, "THEFT", notAMurder));
        attacks.add(new AttackRow(UUID.randomUUID(), notAMurder, "ENTITY", T0, UUID.randomUUID(),
                OVERWORLD, 1, 2, 3, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null));

        database.batch(InvestigationMapper.class, m -> investigations.forEach(m::upsert)).join();
        database.batch(MurderInvestigationMapper.class, m -> murders.forEach(m::insertIfAbsent)).join();
        database.batch(FightMapper.class, m -> fights.forEach(m::insertIfAbsent)).join();
        database.batch(AttackMapper.class, m -> attacks.forEach(m::insertIfAbsent)).join();
        database.batch(CorpseClueMapper.class, m -> {
            players.forEach(m::insertPlayerIfAbsent);
            pets.forEach(m::insertTameableIfAbsent);
        }).join();
        database.batch(ItemClueMapper.class, m -> items.forEach(m::insertIfAbsent)).join();
        database.batch(DetectiveMapper.class, m -> detectives.forEach(m::insert)).join();

        voidedCase = MURDERS.removeLast();
        chargeVoidedCase = MURDERS.getFirst();
        database.transaction(session -> {
            RecordVoidMapper voids = session.getMapper(RecordVoidMapper.class);
            voids.insertVoid(new RecordVoidRow(UUID.randomUUID(), "CASE", voidedCase, T0, UUID.randomUUID(),
                    "Wrong case", true, 0, 0, 0L, null, null));
            voids.insertVoid(new RecordVoidRow(UUID.randomUUID(), "CHARGE", chargeVoidedCase, T0, UUID.randomUUID(),
                    "Wrong suspect", true, 0, 0, 0L, null, null));
        }).join();
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("the boot load asks each table once, not once per case, and loads every case whole")
    void theBootLoadIsOneQueryPerTable() {
        QueryCounter counter = new QueryCounter();
        database.addInterceptor(counter);

        MurderInvestigationPersistenceService service =
                new MurderInvestigationPersistenceService(database, mock(HomelandSecurity.class));
        Map<UUID, MurderInvestigationDtoBuilder> builders = service.loadBuildersAsync().join();
        Map<String, Integer> counts = new TreeMap<>(counter.counts);

        assertThat(counts.values())
                .as("queries per mapper statement: %s", counts)
                .allMatch(count -> count == 1);
        assertThat(counts.values().stream().mapToInt(Integer::intValue).sum())
                .as("one query per table: investigations, murder subtype, fights, attacks, two corpse "
                        + "tables, item clues, detectives")
                .isEqualTo(8);

        assertThat(MURDERS).contains(chargeVoidedCase).doesNotContain(voidedCase);
        assertThat(builders.keySet()).containsExactlyInAnyOrderElementsOf(MURDERS)
                .doesNotContain(notAMurder, voidedCase);
        for (UUID id : MURDERS) {
            int i = SEEDED_AT.get(id);
            MurderInvestigationDtoBuilder builder = builders.get(id);
            assertThat(builder.isComplete()).as("case %s", i).isTrue();
            MurderInvestigationDto dto = builder.build();
            assertThat(dto.titlePlainText()).isEqualTo("Case " + i);
            assertThat(dto.createdAt().toEpochMilliUtc()).isEqualTo(T0 + i * 60_000L);
            assertThat(dto.selfDefence()).isEqualTo(i % 2 == 0);
            assertThat(dto.fight().getAttacks()).hasSize(ATTACKS_PER_CASE);
            assertThat(dto.fight().getFightStart().toEpochMilliUtc()).isEqualTo(T0 + i * 60_000L - 30_000L);
            assertThat(dto.clues()).hasSize(1);
            assertThat(dto.detectives()).hasSize(1);
            assertThat(dto.detectives().iterator().next().progress()).isEqualTo(i);
            if (i % 3 == 0) {
                assertThat(dto.corpse()).isInstanceOf(TameableCorpseDto.class);
            } else {
                assertThat(dto.corpse()).isInstanceOf(PlayerCorpseDto.class);
                assertThat(((PlayerCorpseDto) dto.corpse()).skin()).isNotNull();
            }
        }
    }

    @Test
    @DisplayName("the queries sent together build every case exactly as one module after another does")
    void theParallelLoadMatchesTheSequentialOne() {
        MurderInvestigationPersistenceService service =
                new MurderInvestigationPersistenceService(database, mock(HomelandSecurity.class));
        Map<UUID, MurderInvestigationDtoBuilder> together = service.loadBuildersAsync().join();

        Map<UUID, MurderInvestigationDtoBuilder> inTurn = new ConcurrentHashMap<>();
        for (InvestigationSaveModule module : service.getModules()) {
            module.loadAsync(CaseScope.live()).join().applyTo(inTurn);
        }

        assertThat(together.keySet()).containsExactlyInAnyOrderElementsOf(inTurn.keySet());
        for (UUID id : inTurn.keySet()) {
            assertThat(together.get(id).build())
                    .as("case %s", id)
                    .usingRecursiveComparison()
                    // The time the fight was last active is the build's clock, not anything read.
                    .ignoringFields("fight.lastActivityAtEpochMs")
                    .isEqualTo(inTurn.get(id).build());
        }
    }

    @Test
    @DisplayName("one case loads alone exactly as the boot loads it, and a voided one loads too")
    void oneCaseLoadsAsTheBootLoadsIt() {
        MurderInvestigationPersistenceService service =
                new MurderInvestigationPersistenceService(database, mock(HomelandSecurity.class));
        Map<UUID, MurderInvestigationDtoBuilder> boot = service.loadBuildersAsync().join();
        UUID live = MURDERS.get(7);

        MurderInvestigationDto alone = service.loadOneDtoAsync(live).join().orElseThrow();

        assertThat(alone).usingRecursiveComparison()
                .ignoringFields("fight.lastActivityAtEpochMs")
                .isEqualTo(boot.get(live).build());
        assertThat(service.loadOneDtoAsync(voidedCase).join()).isPresent();
        assertThat(service.loadOneDtoAsync(notAMurder).join()).isEmpty();
    }

    /** Counts every query MyBatis sends, by the mapper statement that sent it. */
    @Intercepts(@Signature(type = Executor.class, method = "query",
            args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}))
    public static final class QueryCounter implements Interceptor {

        final Map<String, Integer> counts = new TreeMap<>();

        @Override
        public Object intercept(Invocation invocation) throws Throwable {
            MappedStatement statement = (MappedStatement) invocation.getArgs()[0];
            synchronized (counts) {
                counts.merge(statement.getId(), 1, Integer::sum);
            }
            return invocation.proceed();
        }

        @Override
        public void setProperties(Properties properties) {
            // Nothing to configure.
        }
    }
}
