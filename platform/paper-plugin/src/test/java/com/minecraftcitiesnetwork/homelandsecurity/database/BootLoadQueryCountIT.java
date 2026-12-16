package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.CorpseClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.DetectiveMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.DetectiveEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemClueEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.PlayerCorpseClueEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoidEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.TameableCorpseClueEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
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
import org.testcontainers.containers.MariaDBContainer;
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
@Testcontainers
class BootLoadQueryCountIT {

    /** A plugin nothing was stubbed on, for code that only needs to be handed one. */
    private static final HomelandSecurity UNUSED_PLUGIN = Plugins.mock();

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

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
        database = TestDatabases.withTables(MARIADB);

        List<InvestigationEntity> investigations = new ArrayList<>();
        List<MurderInvestigationEntity> murders = new ArrayList<>();
        List<FightEntity> fights = new ArrayList<>();
        List<AttackEntity> attacks = new ArrayList<>();
        List<PlayerCorpseClueEntity> players = new ArrayList<>();
        List<TameableCorpseClueEntity> pets = new ArrayList<>();
        List<ItemClueEntity> items = new ArrayList<>();
        List<DetectiveEntity> detectives = new ArrayList<>();

        for (int i = 0; i < CASES; i++) {
            UUID id = UUID.randomUUID();
            MURDERS.add(id);
            SEEDED_AT.put(id, i);
            long at = Times.T0 + i * 60_000L;
            investigations.add(new InvestigationEntity("Case " + i, "OPEN", at, "MURDER", id));
            murders.add(new MurderInvestigationEntity(id, i % 2 == 0, id, "MELEE"));
            fights.add(new FightEntity(id, UUID.randomUUID(), at - 30_000L, at));
            attacks.addAll(attacksOn(id, i, at));
            if (i % 3 == 0) {
                pets.add(new TameableCorpseClueEntity("corpse", "homelandsecurity", "Rex", "A dog", id,
                        UUID.randomUUID(), "TAMEABLE_CORPSE", Players.OVERWORLD, i, 64, -i, 0f, 0f, null, at,
                        UUID.randomUUID(), "WOLF", UUID.randomUUID(), "Rex", "RED"));
            } else {
                players.add(new PlayerCorpseClueEntity("corpse", "homelandsecurity", "Bob", "A body", id,
                        UUID.randomUUID(), "PLAYER_CORPSE", Players.OVERWORLD, i, 64, -i, 0f, 0f, UUID.randomUUID(),
                        at, "skin-" + i, "signature-" + i));
            }
            items.add(new ItemClueEntity("item", "homelandsecurity", "Knife", "Bloody", id, UUID.randomUUID(),
                    "ITEM", Players.OVERWORLD, i, 65, -i, 0f, 0f, UUID.randomUUID(), new byte[]{(byte) i, 7}));
            detectives.add(new DetectiveEntity(UUID.randomUUID(), id, UUID.randomUUID(), i));
        }

        // A case of another type, with rows of its own, which the murder load must not pick up.
        notAMurder = UUID.randomUUID();
        investigations.add(new InvestigationEntity("Not a murder", "OPEN", Times.T0, "THEFT", notAMurder));
        attacks.add(new AttackEntity(UUID.randomUUID(), notAMurder, "ENTITY", Times.T0, UUID.randomUUID(),
                Players.OVERWORLD, 1, 2, 3, true, 1.0, false, null, "ZOMBIE", null, null, null, null, null, null, null, null, null, null, null));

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
            voids.insertVoid(new RecordVoidEntity(UUID.randomUUID(), "CASE", voidedCase, Times.T0, UUID.randomUUID(),
                    "Wrong case", true, 0, 0, 0L, null, null));
            voids.insertVoid(new RecordVoidEntity(UUID.randomUUID(), "CHARGE", chargeVoidedCase, Times.T0, UUID.randomUUID(),
                    "Wrong suspect", true, 0, 0, 0L, null, null));
        }).join();
    }

    /** A case's hits, a second apart, each a creature's on somebody different. */
    private static List<AttackEntity> attacksOn(UUID id, int i, long at) {
        return IntStream.range(0, ATTACKS_PER_CASE)
                .mapToObj(a -> new AttackEntity(UUID.randomUUID(), id, "ENTITY", at - 1_000L * a, UUID.randomUUID(),
                        Players.OVERWORLD, i, a, -i, true, 2.5, a == 0, null, "ZOMBIE",
                        null, null, null, null, null, a, null, null, null, null, null))
                .toList();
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
                new MurderInvestigationPersistenceService(database, UNUSED_PLUGIN, Loggers.quiet("BootLoadQueryCountIT"),
                        UNUSED_PLUGIN::investigationLifecycleConfig,
                        UNUSED_PLUGIN::profileService,
                        UNUSED_PLUGIN::investigationManager, UNUSED_PLUGIN::crimeSceneManager, UNUSED_PLUGIN::emergencyManager, UNUSED_PLUGIN::npcManager);
        Map<UUID, MurderInvestigationDtoBuilder> builders = service.loadBuildersAsync().join();
        Map<String, Integer> counts = new TreeMap<>(counter.counts);

        Assertions.assertThat(counts.values())
                .as("queries per mapper statement: %s", counts)
                .allMatch(count -> count == 1);
        Assertions.assertThat(counts.values().stream().mapToInt(Integer::intValue).sum())
                .as("one query per table: investigations, murder subtype, fights, step-in notices, "
                        + "attacks, two corpse tables, item clues, detectives")
                .isEqualTo(9);

        Assertions.assertThat(MURDERS).contains(chargeVoidedCase).doesNotContain(voidedCase);
        Assertions.assertThat(builders.keySet()).containsExactlyInAnyOrderElementsOf(MURDERS)
                .doesNotContain(notAMurder, voidedCase);
        for (UUID id : MURDERS) {
            int i = SEEDED_AT.get(id);
            MurderInvestigationDtoBuilder builder = builders.get(id);
            Assertions.assertThat(builder.isComplete()).as("case %s", i).isTrue();
            MurderInvestigationDto dto = builder.build();
            Assertions.assertThat(dto.titlePlainText()).isEqualTo("Case " + i);
            Assertions.assertThat(dto.createdAt().toEpochMilliUtc()).isEqualTo(Times.T0 + i * 60_000L);
            Assertions.assertThat(dto.selfDefence()).isEqualTo(i % 2 == 0);
            Assertions.assertThat(dto.fight().attacks()).hasSize(ATTACKS_PER_CASE);
            Assertions.assertThat(dto.fight().fightStart().toEpochMilliUtc()).isEqualTo(Times.T0 + i * 60_000L - 30_000L);
            Assertions.assertThat(dto.clues()).hasSize(1);
            Assertions.assertThat(dto.detectives()).hasSize(1);
            Assertions.assertThat(dto.detectives().iterator().next().progress()).isEqualTo(i);
            if (i % 3 == 0) {
                Assertions.assertThat(dto.corpse()).isInstanceOf(TameableCorpseDto.class);
            } else {
                Assertions.assertThat(dto.corpse()).isInstanceOf(PlayerCorpseDto.class);
                Assertions.assertThat(((PlayerCorpseDto) dto.corpse()).skin()).isPresent();
            }
        }
    }

    @Test
    @DisplayName("the queries sent together build every case exactly as one module after another does")
    void theParallelLoadMatchesTheSequentialOne() {
        MurderInvestigationPersistenceService service =
                new MurderInvestigationPersistenceService(database, UNUSED_PLUGIN, Loggers.quiet("BootLoadQueryCountIT"),
                        UNUSED_PLUGIN::investigationLifecycleConfig,
                        UNUSED_PLUGIN::profileService,
                        UNUSED_PLUGIN::investigationManager, UNUSED_PLUGIN::crimeSceneManager, UNUSED_PLUGIN::emergencyManager, UNUSED_PLUGIN::npcManager);
        Map<UUID, MurderInvestigationDtoBuilder> together = service.loadBuildersAsync().join();

        Map<UUID, MurderInvestigationDtoBuilder> inTurn = new ConcurrentHashMap<>();
        for (InvestigationSaveModule module : service.modules()) {
            module.loadAsync(CaseScope.live()).join().applyTo(inTurn);
        }

        Assertions.assertThat(together.keySet()).containsExactlyInAnyOrderElementsOf(inTurn.keySet());
        for (UUID id : inTurn.keySet()) {
            Assertions.assertThat(together.get(id).build())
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
                new MurderInvestigationPersistenceService(database, UNUSED_PLUGIN, Loggers.quiet("BootLoadQueryCountIT"),
                        UNUSED_PLUGIN::investigationLifecycleConfig,
                        UNUSED_PLUGIN::profileService,
                        UNUSED_PLUGIN::investigationManager, UNUSED_PLUGIN::crimeSceneManager, UNUSED_PLUGIN::emergencyManager, UNUSED_PLUGIN::npcManager);
        Map<UUID, MurderInvestigationDtoBuilder> boot = service.loadBuildersAsync().join();
        UUID live = MURDERS.get(7);

        MurderInvestigationDto alone = service.loadOneDtoAsync(live).join().orElseThrow();

        Assertions.assertThat(alone).usingRecursiveComparison()
                .ignoringFields("fight.lastActivityAtEpochMs")
                .isEqualTo(boot.get(live).build());
        Assertions.assertThat(service.loadOneDtoAsync(voidedCase).join()).isPresent();
        Assertions.assertThat(service.loadOneDtoAsync(notAMurder).join()).isEmpty();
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
