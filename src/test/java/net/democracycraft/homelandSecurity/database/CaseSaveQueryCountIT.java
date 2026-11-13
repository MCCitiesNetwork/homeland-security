package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.data.DescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.KeyedDescribableDtoImp;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.MurderInvestigationDtoImp;
import net.democracycraft.homelandSecurity.internal.data.investigation.clues.item.ItemClueDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaseScope;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationRow;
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
 * A save writes what of a case is new or has changed, and nothing else.
 * <p>
 * Every progress award, status change and detective assignment used to run all seven save modules,
 * one transaction each, sending every attack of the fight again - item bytes and all - with every
 * item clue, the fight and the corpse, as upserts that changed nothing. This loads a case with a
 * large fight the way the boot does, changes it, and counts the statements that reach the database.
 */
@Testcontainers(disabledWithoutDocker = true)
class CaseSaveQueryCountIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final int ATTACKS = 400;
    /** Far from zero and from now, so a time read back as 1970 or as the clock cannot pass. */
    private static final long OPENED_AT = 1_712_345_678_000L;

    private static HomelandDatabase database;
    private static final StatementCounter COUNTER = new StatementCounter();

    @BeforeAll
    static void open() {
        database = TestDatabases.withTables(MYSQL);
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

        assertThat(COUNTER.updates)
                .containsEntry("InvestigationMapper.upsert", 1)
                .containsEntry("MurderInvestigationMapper.insertIfAbsent", 1)
                .containsEntry("FightMapper.insertIfAbsent", 1)
                .containsEntry("AttackMapper.insertIfAbsent", ATTACKS)
                .containsEntry("CorpseClueMapper.insertPlayerIfAbsent", 1)
                .containsEntry("ItemClueMapper.insertIfAbsent", 2)
                .containsEntry("DetectiveMapper.insert", 1);

        MurderInvestigationDto loaded = load(newService(), id);
        assertThat(loaded.fight().getAttacks()).hasSize(ATTACKS);
        assertThat(loaded.clues()).hasSize(2);
        assertThat(loaded.detectives()).hasSize(1);
    }

    @Test
    @DisplayName("a status change on a loaded case sends the investigation row and nothing for its attacks")
    void aStatusChangeSendsOnlyTheInvestigationRow() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        COUNTER.reset();
        service.saveAsync(with(loaded, "SOLVED", loaded.fight(), loaded.clues())).join();

        assertThat(COUNTER.updates).as("writes").containsExactly(Map.entry("InvestigationMapper.upsert", 1));
        assertThat(COUNTER.queries).as("reads").isEmpty();
        assertThat(statusOf(id)).isEqualTo("SOLVED");
    }

    @Test
    @DisplayName("a save of a loaded case that changed nothing sends nothing")
    void anUnchangedSaveSendsNothing() {
        UUID id = seed();
        MurderInvestigationPersistenceService service = newService();
        MurderInvestigationDto loaded = load(service, id);

        COUNTER.reset();
        service.saveAsync(loaded).join();

        assertThat(COUNTER.updates).isEmpty();
        assertThat(COUNTER.queries).isEmpty();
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
                List.of(new DetectiveDtoImp(DANA, 47)), loaded.corpse(), loaded.selfDefence(), loaded.fight(),
                loaded.deathCause());
        service.saveAsync(progressed).join();

        assertThat(COUNTER.updates).as("writes").containsExactly(Map.entry("DetectiveMapper.updateProgress", 1));
        assertThat(load(newService(), id).detectives())
                .singleElement()
                .satisfies(detective -> assertThat(detective.progress()).isEqualTo(47));

        COUNTER.reset();
        service.saveAsync(progressed).join();
        assertThat(COUNTER.updates).as("an unchanged save after it").isEmpty();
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

        assertThat(statusOf(id)).isEqualTo("SOLVED");
        assertThat(load(newService(), id).createdAt().toEpochMilliUtc()).isEqualTo(OPENED_AT);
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
        assertThat(COUNTER.updates).containsExactly(Map.entry("AttackMapper.insertIfAbsent", 1));
        assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.getUniqueIdentifier())).join())
                .isNotNull();

        COUNTER.reset();
        service.saveAsync(changed).join();
        assertThat(COUNTER.updates).as("the second save of the same case").isEmpty();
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
        assertThatThrownBy(() -> service.saveAsync(with(loaded, loaded.status(), fight, refused)).join());
        assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.getUniqueIdentifier())).join())
                .as("rolled back with the clue")
                .isNull();

        List<ClueDto> fixed = new ArrayList<>(loaded.clues());
        fixed.add(itemClue(id, clueId, "Knife"));
        COUNTER.reset();
        service.saveAsync(with(loaded, loaded.status(), fight, fixed)).join();

        assertThat(COUNTER.updates).containsExactlyInAnyOrderEntriesOf(Map.of(
                "AttackMapper.insertIfAbsent", 1,
                "ItemClueMapper.insertIfAbsent", 1));
        assertThat(database.query(AttackMapper.class, mapper -> mapper.selectById(added.getUniqueIdentifier())).join())
                .isNotNull();
    }

    /** A case saved whole by one server, for another to load. */
    private static UUID seed() {
        UUID id = UUID.randomUUID();
        newService().saveAsync(openCase(id)).join();
        return id;
    }

    private static MurderInvestigationPersistenceService newService() {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger(CaseSaveQueryCountIT.class.getName()));
        return new MurderInvestigationPersistenceService(database, plugin);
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
                .map(InvestigationRow::status)
                .findFirst()
                .orElseThrow();
    }

    /** Bob, beaten to death by Alice over a long fight, with two items left at the scene. */
    private static MurderInvestigationDto openCase(UUID id) {
        Fights fight = Fights.fight();
        for (int i = 0; i < ATTACKS - 1; i++) {
            if (i % 2 == 0) {
                fight.melee(ALICE, BOB);
            } else {
                fight.melee(BOB, ALICE);
            }
        }
        fight.kill(ALICE, BOB);
        // The fixture names a fight by its size, and every case here needs a fight of its own.
        FightDtoImp built = fight.build();
        FightDto ownFight = new FightDtoImp(built.getFightStart(), built.getFightEnd(), built.getAttacks(),
                built.getInvolvedPlayers(), UUID.randomUUID());

        PlayerCorpseDto corpse = PlayerCorpseDto.of(id, BOB, UUID.randomUUID(), TimestampDto.of(OPENED_AT),
                LocationDto.of(OVERWORLD, 118.5D, 71.0D, -240.5D), "Bob", null);
        List<ClueDto> clues = List.of(
                itemClue(id, UUID.randomUUID(), "Knife"),
                itemClue(id, UUID.randomUUID(), "Bow"));

        return new MurderInvestigationDtoImp(id, "Bob Murder", "OPEN", TimestampDto.of(OPENED_AT), clues,
                List.of(new DetectiveDtoImp(DANA, 12)), corpse, false, ownFight, DeathCause.MELEE);
    }

    private static MurderInvestigationDto with(MurderInvestigationDto dto, String status, FightDto fight,
                                               List<? extends ClueDto> clues) {
        return new MurderInvestigationDtoImp(dto.uniqueIdentifier(), dto.titlePlainText(), status, dto.createdAt(),
                clues, dto.detectives(), dto.corpse(), dto.selfDefence(), fight, dto.deathCause());
    }

    private static FightDto withAttack(FightDto fight, AttackDto attack) {
        List<AttackDto> attacks = new ArrayList<>(fight.getAttacks());
        attacks.add(attack);
        return new FightDtoImp(fight.getFightStart(), fight.getFightEnd(), attacks, fight.getInvolvedPlayers(),
                fight.getFightUniqueIdentifier());
    }

    private static AttackDto attack(long at) {
        return WeaponAttackDto.of(TimestampDto.of(at), ALICE, BOB, LocationDto.of(OVERWORLD, 3.5D, 64.0D, -7.5D),
                true, 3.5D, false, Fights.swordBytes());
    }

    private static ItemClueDto itemClue(UUID investigation, UUID clue, String name) {
        return new ItemClueDtoImp(clue, ALICE,
                new KeyedDescribableDtoImp("homelandsecurity", "item", new DescribableDtoImp(name, "Bloody")),
                LocationDto.of(OVERWORLD, 119.0D, 71.0D, -241.0D), new byte[]{7, 1, 9}, investigation);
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
