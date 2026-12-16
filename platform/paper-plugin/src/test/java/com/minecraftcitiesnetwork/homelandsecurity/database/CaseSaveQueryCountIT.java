package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.DescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.KeyedDescribableDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.DetectiveDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemClueDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttackMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.InvestigationEntity;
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
 * A save writes what of a case is new or has changed, and nothing else.
 * <p>
 * Every progress award, status change and detective assignment used to run all seven save modules,
 * one transaction each, sending every attack of the fight again - item bytes and all - with every
 * item clue, the fight and the corpse, as upserts that changed nothing. This loads a case with a
 * large fight the way the boot does, changes it, and counts the statements that reach the database.
 */
@Testcontainers
class CaseSaveQueryCountIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static final int ATTACKS = 400;
    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long OPENED_AT = 1_712_345_678_000L;

    private static HomelandDatabase database;
    private static final StatementCounter COUNTER = new StatementCounter();

    @BeforeAll
    static void open() {
        database = TestDatabases.withTables(MARIADB);
        database.addInterceptor(COUNTER);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("a new case is written whole")
    void aNewCaseIsWrittenWhole() {
        UUID id = UUID.randomUUID();
        COUNTER.reset();
        newService().saveAsync(openCase(id)).join();

        Assertions.assertThat(COUNTER.updates)
                .containsEntry("MariaInvestigationMapper.upsert", 1)
                .containsEntry("MariaMurderInvestigationMapper.insertIfAbsent", 1)
                .containsEntry("MariaFightMapper.insertIfAbsent", 1)
                .containsEntry("MariaAttackMapper.insertIfAbsent", ATTACKS)
                .containsEntry("MariaCorpseClueMapper.insertPlayerIfAbsent", 1)
                .containsEntry("MariaItemClueMapper.insertIfAbsent", 2)
                .containsEntry("MariaDetectiveMapper.insert", 1);

        MurderInvestigationDto loaded = load(newService(), id);
        Assertions.assertThat(loaded.fight().attacks()).hasSize(ATTACKS);
        Assertions.assertThat(loaded.clues()).hasSize(2);
        Assertions.assertThat(loaded.detectives()).hasSize(1);
    }

    @Test
    @DisplayName("a status change on a loaded case sends the investigation row and nothing for its attacks")
    void aStatusChangeSendsOnlyTheInvestigationRow() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        COUNTER.reset();
        service.saveAsync(with(loaded, "SOLVED", loaded.fight(), loaded.clues())).join();

        Assertions.assertThat(COUNTER.updates).as("writes").containsExactly(Map.entry("MariaInvestigationMapper.upsert", 1));
        Assertions.assertThat(COUNTER.queries).as("reads").isEmpty();
        Assertions.assertThat(statusOf(id)).isEqualTo("SOLVED");
    }

    @Test
    @DisplayName("a save of a loaded case that changed nothing sends nothing")
    void anUnchangedSaveSendsNothing() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        COUNTER.reset();
        service.saveAsync(loaded).join();

        Assertions.assertThat(COUNTER.updates).isEmpty();
        Assertions.assertThat(COUNTER.queries).isEmpty();
    }

    @Test
    @DisplayName("a detective's progress is written to their row, and survives the next load")
    void aDetectivesProgressIsWritten() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        COUNTER.reset();
        MurderInvestigationDto progressed = new MurderInvestigationDtoImp(loaded.uniqueIdentifier(),
                loaded.titlePlainText(), loaded.status(), loaded.createdAt(), loaded.clues(),
                List.of(new DetectiveDtoImp(Players.DANA, 47)), loaded.corpse(), loaded.selfDefence(), loaded.fight(),
                loaded.deathCause());
        service.saveAsync(progressed).join();

        Assertions.assertThat(COUNTER.updates).as("writes").containsExactly(Map.entry("MariaDetectiveMapper.updateProgress", 1));
        Assertions.assertThat(load(newService(), id).detectives())
                .singleElement()
                .satisfies(detective -> Assertions.assertThat(detective.progress()).isEqualTo(47));

        COUNTER.reset();
        service.saveAsync(progressed).join();
        Assertions.assertThat(COUNTER.updates).as("an unchanged save after it").isEmpty();
    }

    @Test
    @DisplayName("a save never moves the time a case was opened")
    void aSaveKeepsTheOpeningTime() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        // A case carrying the wrong time, as every loaded case did when it was stamped at boot.
        service.saveAsync(new MurderInvestigationDtoImp(loaded.uniqueIdentifier(), loaded.titlePlainText(),
                "SOLVED", TimestampDto.of(OPENED_AT + 86_400_000L), loaded.clues(), loaded.detectives(),
                loaded.corpse(), loaded.selfDefence(), loaded.fight(), loaded.deathCause())).join();

        Assertions.assertThat(statusOf(id)).isEqualTo("SOLVED");
        Assertions.assertThat(load(newService(), id).createdAt().toEpochMilliUtc()).isEqualTo(OPENED_AT);
    }

    @Test
    @DisplayName("an attack added to a loaded case is written, once, and alone")
    void aNewAttackIsWritten() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);
        AttackDto added = attack(OPENED_AT + 5_000L);
        MurderInvestigationDto changed = with(loaded, loaded.status(), withAttack(loaded.fight(), added), loaded.clues());

        COUNTER.reset();
        service.saveAsync(changed).join();
        Assertions.assertThat(COUNTER.updates).containsExactly(Map.entry("MariaAttackMapper.insertIfAbsent", 1));
        Assertions.assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.uniqueIdentifier())).join())
                .isPresent();

        COUNTER.reset();
        service.saveAsync(changed).join();
        Assertions.assertThat(COUNTER.updates).as("the second save of the same case").isEmpty();
    }

    @Test
    @DisplayName("a save that fails marks nothing stored, and the next save writes what it lost")
    void aFailedSaveLosesNothing() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);
        AttackDto added = attack(OPENED_AT + 7_000L);
        FightDto fight = withAttack(loaded.fight(), added);
        UUID clueId = UUID.randomUUID();

        // A name longer than its column: MySQL refuses the row, and the transaction with it.
        List<ClueDto> refused = new ArrayList<>(loaded.clues());
        refused.add(itemClue(id, clueId, "x".repeat(300)));
        Assertions.assertThatThrownBy(() -> service.saveAsync(with(loaded, loaded.status(), fight, refused)).join());
        Assertions.assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.uniqueIdentifier())).join())
                .as("rolled back with the clue")
                .isEmpty();

        List<ClueDto> fixed = new ArrayList<>(loaded.clues());
        fixed.add(itemClue(id, clueId, "Knife"));
        COUNTER.reset();
        service.saveAsync(with(loaded, loaded.status(), fight, fixed)).join();

        Assertions.assertThat(COUNTER.updates).containsExactlyInAnyOrderEntriesOf(Map.of(
                "MariaAttackMapper.insertIfAbsent", 1,
                "MariaItemClueMapper.insertIfAbsent", 1));
        Assertions.assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.uniqueIdentifier())).join())
                .isPresent();
    }

    /** A case saved whole by one server, for another to load. */
    private static UUID seed() {
        UUID id = UUID.randomUUID();
        newService().saveAsync(openCase(id)).join();
        return id;
    }

    private static MurderInvestigationPersistenceService newService() {
        HomelandSecurity plugin = Plugins.mock();
        return new MurderInvestigationPersistenceService(database, plugin, Loggers.quiet(CaseSaveQueryCountIT.class.getName()),
                plugin::investigationLifecycleConfig, plugin::profileService,
                plugin::investigationManager, plugin::crimeSceneManager, plugin::emergencyManager, plugin::npcManager);
    }

    private static MurderInvestigationDto load(MurderInvestigationPersistenceService service, UUID id) {
        return service.loadDtosAsync().join().dtos().stream()
                .filter(dto -> dto.uniqueIdentifier().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static String statusOf(UUID id) {
        return database.query(InvestigationMapper.class, mapper -> mapper.selectIn(CaseScope.one(id))).join().stream()
                .filter(row -> row.investigationUniqueIdentifier().equals(id))
                .map(InvestigationEntity::status)
                .findFirst()
                .orElseThrow();
    }

    /** Bob, beaten to death by Alice over a long fight, with two items left at the scene. */
    private static MurderInvestigationDto openCase(UUID id) {
        Fights fight = Fights.fight();
        for (int i = 0; i < ATTACKS - 1; i++) {
            if (i % 2 == 0) {
                fight.melee(Players.ALICE, Players.BOB);
            } else {
                fight.melee(Players.BOB, Players.ALICE);
            }
        }
        fight.kill(Players.ALICE, Players.BOB);
        // The fixture names a fight by its size, and every case here needs a fight of its own.
        FightDtoImp built = fight.build();
        FightDto ownFight = new FightDtoImp(built.fightStart(), built.fightEnd(), built.attacks(),
                built.involvedPlayers(), UUID.randomUUID());

        PlayerCorpseDto corpse = PlayerCorpseDto.of(id, Players.BOB, UUID.randomUUID(), TimestampDto.of(OPENED_AT),
                LocationDto.of(Players.OVERWORLD, 118.5D, 71.0D, -240.5D), "Bob");
        List<ClueDto> clues = List.of(
                itemClue(id, UUID.randomUUID(), "Knife"),
                itemClue(id, UUID.randomUUID(), "Bow"));

        return new MurderInvestigationDtoImp(id, "Bob Murder", "OPEN", TimestampDto.of(OPENED_AT), clues,
                List.of(new DetectiveDtoImp(Players.DANA, 12)), corpse, false, ownFight, DeathCause.MELEE);
    }

    private static MurderInvestigationDto with(MurderInvestigationDto dto, String status, FightDto fight,
                                               List<? extends ClueDto> clues) {
        return new MurderInvestigationDtoImp(dto.uniqueIdentifier(), dto.titlePlainText(), status, dto.createdAt(),
                clues, dto.detectives(), dto.corpse(), dto.selfDefence(), fight, dto.deathCause());
    }

    private static FightDto withAttack(FightDto fight, AttackDto attack) {
        List<AttackDto> attacks = new ArrayList<>(fight.attacks());
        attacks.add(attack);
        return new FightDtoImp(fight.fightStart(), fight.fightEnd(), attacks, fight.involvedPlayers(),
                fight.fightUniqueIdentifier());
    }

    private static AttackDto attack(long at) {
        return WeaponAttackDto.of(TimestampDto.of(at), Players.ALICE, Players.BOB, LocationDto.of(Players.OVERWORLD, 3.5D, 64.0D, -7.5D),
                true, 3.5D, false, Fights.swordBytes());
    }

    private static ItemClueDto itemClue(UUID investigation, UUID clue, String name) {
        return new ItemClueDtoImp(clue, Players.ALICE,
                new KeyedDescribableDto("homelandsecurity", "item", new DescribableDto(name, "Bloody")),
                LocationDto.of(Players.OVERWORLD, 119.0D, 71.0D, -241.0D), new byte[]{7, 1, 9}, investigation);
    }

    /** Counts every statement MyBatis runs, reads and writes apart, by mapper and method. */
    @Intercepts({
            @Signature(type = Executor.class, method = "query",
                    args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
            @Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class})
    })
    public static final class StatementCounter implements Interceptor {

        final Map<String, Integer> queries = new TreeMap<>();
        final Map<String, Integer> updates = new TreeMap<>();

        synchronized void reset() {
            queries.clear();
            updates.clear();
        }

        @Override
        public Object intercept(Invocation invocation) throws Throwable {
            MappedStatement statement = (MappedStatement) invocation.getArgs()[0];
            String id = statement.getId();
            String name = id.substring(id.lastIndexOf('.', id.lastIndexOf('.') - 1) + 1);
            synchronized (this) {
                (invocation.getMethod().getName().equals("update") ? updates : queries).merge(name, 1, Integer::sum);
            }
            return invocation.proceed();
        }

        @Override
        public void setProperties(Properties properties) {
            // Nothing to configure.
        }
    }
}
