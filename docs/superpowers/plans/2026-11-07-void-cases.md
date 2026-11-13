# Void Cases and Charges Implementation Plan

**Goal:** DHS voids a case or a charge instead of asking for a delete; the player gets what a delete
gives them, the evidence stays, and the owner reviews every void in game.
**Spec:** `docs/superpowers/specs/2026-11-07-void-cases-design.md`

## Stack

Built on `democracylib/9-database-sessions`, whose MyBatis mappers, `HomelandDatabase.transaction`
and `MenuDialogs` this uses. Each branch passes `./gradlew build` on its own.

| Branch | Tasks | Deliverable |
| --- | --- | --- |
| `void/1-void-records` | spec, plan, 1-3 | erasure names what it erases; void tables; the void model |
| `void/2-case-loading` | 4-5 | boot leaves voided cases out; one case loads alone; unload without delete |
| `void/3-voiding` | 6-8 | the voider, Void Case, Void Charge in place of Remove Charge |
| `void/4-review` | 9-11 | the Voided list and detail dialogs, webhooks, docs |

`gh stack init void/1-void-records void/2-case-loading void/3-voiding void/4-review` once the
branches exist; submit when the user says so.

---

## Task 1: The erasure plan names the charges it erases

**Files:** modify `internal/gameplay/record/CaseRecordErasure.java` (`Plan` at line 58,
`planErasing` return at line 255); test `internal/gameplay/record/CaseRecordErasureTest.java`.
**Interfaces:** `CaseRecordErasure.Plan#chargesErased(): List<WantedLevelHistoryEntryDto>` - every
charge (`isCharge()`) in `wantedEntriesToDelete`, oldest first. Escape charges the rule takes with a
jailing are included; custody clears and removal rows are not.

- [ ] Write the failing tests, in `CaseRecordErasureTest`, using its `charge`, `jail`, `clear`
  helpers:

```java
@Test
@DisplayName("the plan names each charge it erases, and nothing that is not a charge")
void thePlanNamesTheChargesItErases() {
    WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
    JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
    WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
    WantedLevelHistoryEntryDto trespass = charge("trespass", T0 + 9_000, 0, 2, null, 4, "Trespass");

    CaseRecordErasure.Plan plan = CaseRecordErasure.plan(CASE, ALICE,
            List.of(murder, custodyClear, trespass), List.of(jailed));

    assertThat(plan.chargesErased()).containsExactly(murder);
    assertThat(plan.wantedEntriesToDelete()).contains(custodyClear.changeUuid());
}

@Test
@DisplayName("erasing what a plan names leaves nothing for a second plan to erase")
void aSecondPlanErasesNothing() {
    WantedLevelHistoryEntryDto murder = charge("murder", T0 + 1_000, 0, 1, CASE, 15, "Murder of Steve");
    JailHistoryDto jailed = jail("jailed", JailHistoryType.JAIL, T0 + 5_000, OFFICER, "Murder of Steve");
    WantedLevelHistoryEntryDto custodyClear = clear("custody", T0 + 5_000, 1, OFFICER, "Murder of Steve");
    JailHistoryDto released = jail("released", JailHistoryType.RELEASE, T0 + 90_000, "system:expiry", "Sentence served");
    List<WantedLevelHistoryEntryDto> wanted = List.of(murder, custodyClear);
    List<JailHistoryDto> jail = List.of(jailed, released);

    CaseRecordErasure.Plan first = CaseRecordErasure.plan(CASE, ALICE, wanted, jail);
    List<WantedLevelHistoryEntryDto> wantedAfter = wanted.stream()
            .filter(entry -> !first.wantedEntriesToDelete().contains(entry.changeUuid())).toList();
    List<JailHistoryDto> jailAfter = jail.stream()
            .filter(event -> !first.jailEntriesToDelete().contains(event.changeUuid())).toList();

    assertThat(CaseRecordErasure.plan(CASE, ALICE, wantedAfter, jailAfter).isEmpty()).isTrue();
    assertThat(CaseRecordErasure.planForCharges(Set.of(murder.changeUuid()), ALICE, wantedAfter, jailAfter)
            .isEmpty()).isTrue();
}
```

- [ ] Run `./gradlew test --tests "*CaseRecordErasureTest"` and expect FAIL: `chargesErased()` does
  not exist (compile error).
- [ ] Implement: add `@NotNull List<WantedLevelHistoryEntryDto> chargesErased` to `Plan` after
  `wantedEntriesToDelete`, copied with `List.copyOf` in the compact constructor; document it in
  the record's javadoc. In `planErasing`, build it from the sorted `wanted` list:
  `wanted.stream().filter(e -> e.isCharge() && wantedToDelete.contains(e.changeUuid())).toList()`,
  and compute `chargesDeleted` as its size. Fix the other `new Plan(` call sites
  (`grep -rn "new CaseRecordErasure.Plan\|new Plan(" src`).
- [ ] Run the same command and expect PASS. If `aSecondPlanErasesNothing` fails, the Clear Records
  retry in the spec is not safe: stop and report before going on.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Name the charges an erasure takes off`.

## Task 2: Store voids

**Files:** modify `src/main/resources/schema/tables.sql` (the two tables from the spec's Data
section, after `investigations`), the schema snapshot under `src/test/resources/schema/`,
`internal/util/database/DatabaseMappers.java:38` (add `RecordVoidMapper.class`); create
`internal/util/database/mapper/RecordVoidRow.java`, `RecordVoidChargeRow.java`,
`RecordVoidMapper.java`; test `database/RecordVoidPersistenceIT.java`.
**Interfaces:**

```java
public record RecordVoidRow(@NotNull UUID voidUuid, @NotNull String voidKind,
        @Nullable UUID investigationUniqueIdentifier, long voidedAtEpochMs,
        @NotNull UUID voidedByUniqueIdentifier, @NotNull String reason, boolean recordsErased,
        int jailingsErased, int playersReleased, long fineCentsCancelled) {}

public record RecordVoidChargeRow(@NotNull UUID changeUuid, @NotNull UUID voidUuid,
        @NotNull UUID criminalUniqueIdentifier, @Nullable UUID investigationUniqueIdentifier,
        long changedAtEpochMs, int wantedPoints, @Nullable Integer sentenceMinutes,
        @Nullable Long fineCents, @Nullable String reason) {}

public interface RecordVoidMapper {
    void insertVoid(@NotNull RecordVoidRow row);          // plain INSERT: a void is written once
    void insertCharge(@NotNull RecordVoidChargeRow row);  // plain INSERT: a charge is in one void
    int markRecordsErased(@Param("id") @NotNull UUID voidUuid);
    @NotNull List<RecordVoidRow> selectAll();             // newest first
    @NotNull List<RecordVoidChargeRow> selectCharges(@Param("id") @NotNull UUID voidUuid); // oldest first
    int deleteVoid(@Param("id") @NotNull UUID voidUuid);
}
```

The inserts are plain `INSERT`, not upserts, on purpose: two DHS members voiding the same charge at
once must have the second transaction fail on the primary key, not overwrite the first.

- [ ] Write the failing test, modelled on `RecordPersistenceIT`:

```java
@Testcontainers(disabledWithoutDocker = true)
class RecordVoidPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static final long T0 = 1_712_345_678_000L;
    private static HomelandDatabase database;

    @BeforeAll
    static void open() { database = TestDatabases.withTables(MYSQL); }

    @AfterAll
    static void close() { database.close(); }

    @Test
    @DisplayName("a void and its charges read back exactly as written")
    void aVoidRoundTrips() {
        UUID caseId = seedCase();
        RecordVoidRow written = new RecordVoidRow(UUID.randomUUID(), "CASE", caseId, T0 + 11,
                UUID.randomUUID(), "Bystander named by the old blame rule", false, 2, 1, 42_00L);
        RecordVoidChargeRow timed = new RecordVoidChargeRow(UUID.randomUUID(), written.voidUuid(),
                UUID.randomUUID(), caseId, T0 + 3, 2, 15, 840_00L, "Murder of Steve");
        RecordVoidChargeRow untimed = new RecordVoidChargeRow(UUID.randomUUID(), written.voidUuid(),
                UUID.randomUUID(), null, T0 + 7, 3, null, null, null);

        database.transaction(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            mapper.insertVoid(written);
            mapper.insertCharge(timed);
            mapper.insertCharge(untimed);
        }).join();

        assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .contains(written);
        assertThat(database.query(RecordVoidMapper.class, m -> m.selectCharges(written.voidUuid())).join())
                .containsExactly(timed, untimed);
        assertThat(database.write(RecordVoidMapper.class, m -> m.markRecordsErased(written.voidUuid())).join())
                .isEqualTo(1);
        assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .filteredOn(row -> row.voidUuid().equals(written.voidUuid()))
                .singleElement().extracting(RecordVoidRow::recordsErased).isEqualTo(true);
    }

    @Test
    @DisplayName("a charge already in a void cannot go into a second one")
    void aChargeIsInOneVoid() {
        RecordVoidRow first = chargeVoid(null);
        RecordVoidRow second = chargeVoid(null);
        UUID charge = UUID.randomUUID();
        database.transaction(session -> {
            session.getMapper(RecordVoidMapper.class).insertVoid(first);
            session.getMapper(RecordVoidMapper.class).insertCharge(chargeRow(charge, first.voidUuid()));
        }).join();

        assertThatThrownBy(() -> database.transaction(session -> {
            session.getMapper(RecordVoidMapper.class).insertVoid(second);
            session.getMapper(RecordVoidMapper.class).insertCharge(chargeRow(charge, second.voidUuid()));
        }).join()).isInstanceOf(CompletionException.class);
        assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .noneMatch(row -> row.voidUuid().equals(second.voidUuid()));
    }

    @Test
    @DisplayName("deleting a case deletes its voids, case and charge alike, with their charges")
    void deletingACaseTakesItsVoids() {
        UUID caseId = seedCase();
        RecordVoidRow caseVoid = new RecordVoidRow(UUID.randomUUID(), "CASE", caseId, T0 + 5,
                UUID.randomUUID(), "Wrong case", true, 0, 0, 0L);
        RecordVoidRow chargeVoid = chargeVoid(caseId);
        database.transaction(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            mapper.insertVoid(caseVoid);
            mapper.insertVoid(chargeVoid);
            mapper.insertCharge(chargeRow(UUID.randomUUID(), chargeVoid.voidUuid()));
        }).join();

        database.update(InvestigationMapper.class, m -> m.deleteById(caseId)).join();

        assertThat(database.query(RecordVoidMapper.class, RecordVoidMapper::selectAll).join())
                .noneMatch(row -> caseId.equals(row.investigationUniqueIdentifier()));
        assertThat(database.query(RecordVoidMapper.class, m -> m.selectCharges(chargeVoid.voidUuid())).join())
                .isEmpty();
    }

    private static UUID seedCase() {
        UUID id = UUID.randomUUID();
        database.update(InvestigationMapper.class,
                m -> m.upsert(new InvestigationRow("Murder of Steve", "SOLVED", T0, "MURDER", id))).join();
        return id;
    }

    private static RecordVoidRow chargeVoid(@Nullable UUID caseId) {
        return new RecordVoidRow(UUID.randomUUID(), "CHARGE", caseId, T0 + 9, UUID.randomUUID(),
                "Wrong suspect", true, 1, 0, 0L);
    }

    private static RecordVoidChargeRow chargeRow(UUID charge, UUID voidUuid) {
        return new RecordVoidChargeRow(charge, voidUuid, UUID.randomUUID(), null, T0 + 1, 1, 10, null, "Assault");
    }
}
```

- [ ] Run `./gradlew test --tests "*RecordVoidPersistenceIT" --tests "*SchemaSnapshotTest" --tests "*DatabaseMappersTest"`
  and expect FAIL: the mapper and rows do not exist (compile error). With Docker not running the
  IT skips, so start Docker first.
- [ ] Implement the rows, the mapper (select every column by its component's name; `selectAll`
  `ORDER BY voided_at_epoch_ms DESC`, `selectCharges` `ORDER BY changed_at_epoch_ms`), the two
  tables in `tables.sql`, the snapshot statements, and the `DatabaseMappers` entry. No migration
  (see the spec).
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Keep a record of each void`.

## Task 3: The void model

**Files:** create under `internal/gameplay/record/voiding/`: `VoidKind.java`, `VoidedCharge.java`,
`RecordVoid.java`, `VoidSnapshot.java`, `RecordVoids.java`; test
`internal/gameplay/record/voiding/VoidSnapshotTest.java` and `RecordVoidsTest.java`.
**Interfaces:**

```java
public enum VoidKind { CASE, CHARGE }

/** One charge a void took off. */
public record VoidedCharge(@NotNull UUID changeUuid, @NotNull UUID criminal, @Nullable UUID caseId,
        long filedAtEpochMs, int wantedPoints, @Nullable Integer sentenceMinutes, long fineCents,
        @Nullable String reason) {
    static @NotNull VoidedCharge of(@NotNull WantedLevelHistoryEntryDto charge);
    @NotNull RecordVoidChargeRow toRow(@NotNull UUID voidUuid);
    static @NotNull VoidedCharge fromRow(@NotNull RecordVoidChargeRow row);
}

public record RecordVoid(@NotNull UUID voidUuid, @NotNull VoidKind kind, @Nullable UUID caseId,
        long voidedAtEpochMs, @NotNull UUID voidedBy, @NotNull String reason, boolean recordsErased,
        int chargesErased, int jailingsErased, int playersReleased, long fineCentsCancelled) {
    @NotNull RecordVoidRow toRow();
    static @NotNull RecordVoid fromRow(@NotNull RecordVoidRow row, int chargesErased);
    @NotNull RecordVoid withRecordsErased();
}

/** What a void writes, worked out from the eraser's preview before anything is erased. */
public record VoidSnapshot(@NotNull RecordVoid header, @NotNull List<VoidedCharge> charges) {
    static @NotNull VoidSnapshot of(@NotNull UUID voidUuid, @NotNull VoidKind kind, @Nullable UUID caseId,
            long now, @NotNull UUID voidedBy, @NotNull String reason, @NotNull CaseRecordEraser.Preview preview);
}

/** Every void, held in memory; main thread only. */
public final class RecordVoids {
    public @NotNull List<RecordVoid> newestFirst();
    public @NotNull Optional<RecordVoid> find(@NotNull UUID voidUuid);
    public boolean isCaseVoided(@NotNull UUID caseId);
    public void put(@NotNull RecordVoid recordVoid);
    public void remove(@NotNull UUID voidUuid);
    public void replaceAll(@NotNull Collection<RecordVoid> voids);
}
```

`RecordVoid.chargesErased` is not a column: `RecordVoids` is filled at boot from `selectAll` plus a
`COUNT(*) ... GROUP BY void_uuid` (add `selectChargeCounts()` to `RecordVoidMapper`, returning
`List<VoidChargeCountRow(UUID voidUuid, int charges)>`), so the list dialog shows counts without
reading every snapshot.

- [ ] Write the failing tests:

```java
class VoidSnapshotTest {

    private static final long T0 = 1_712_345_678_000L;
    private static final UUID CASE = UUID.nameUUIDFromBytes("case".getBytes(StandardCharsets.UTF_8));
    private static final UUID ALICE = UUID.nameUUIDFromBytes("alice".getBytes(StandardCharsets.UTF_8));
    private static final UUID BOB = UUID.nameUUIDFromBytes("bob".getBytes(StandardCharsets.UTF_8));
    private static final UUID DHS = UUID.nameUUIDFromBytes("dhs".getBytes(StandardCharsets.UTF_8));

    @Test
    @DisplayName("the snapshot holds every charge each plan erases, every field carried over")
    void theSnapshotHoldsEveryErasedCharge() {
        WantedLevelHistoryEntryDto aliceMurder = WantedLevelHistoryEntryDtoImp.create(ALICE, 1, 3,
                "officer", "Murder of Steve", CASE, null, 15, null, OptionalLong.of(840_00L));
        WantedLevelHistoryEntryDto bobMurder = WantedLevelHistoryEntryDtoImp.create(BOB, 0, 1,
                "officer", "Accessory", CASE, null, null, null, OptionalLong.empty());
        CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(List.of(
                plan(ALICE, aliceMurder, 1, 42_00L), plan(BOB, bobMurder, 0, 0L)), 1);
        UUID voidUuid = UUID.randomUUID();

        VoidSnapshot snapshot = VoidSnapshot.of(voidUuid, VoidKind.CASE, CASE, T0 + 500, DHS,
                "Bystanders", preview);

        assertThat(snapshot.header()).isEqualTo(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0 + 500,
                DHS, "Bystanders", false, 2, 1, 1, 42_00L));
        assertThat(snapshot.charges()).containsExactly(
                new VoidedCharge(aliceMurder.changeUuid(), ALICE, CASE, aliceMurder.changedAtEpochMs(),
                        2, 15, 840_00L, "Murder of Steve"),
                new VoidedCharge(bobMurder.changeUuid(), BOB, CASE, bobMurder.changedAtEpochMs(),
                        1, null, 0L, "Accessory"));
    }

    @Test
    @DisplayName("a charge and its row convert both ways without losing a field")
    void aChargeRoundTripsThroughItsRow() {
        UUID voidUuid = UUID.randomUUID();
        VoidedCharge charge = new VoidedCharge(UUID.randomUUID(), ALICE, CASE, T0 + 3, 2, 15, 840_00L, "Murder");
        VoidedCharge untimed = new VoidedCharge(UUID.randomUUID(), BOB, null, T0 + 7, 3, null, 0L, null);

        assertThat(VoidedCharge.fromRow(charge.toRow(voidUuid))).isEqualTo(charge);
        assertThat(VoidedCharge.fromRow(untimed.toRow(voidUuid))).isEqualTo(untimed);
        assertThat(untimed.toRow(voidUuid).fineCents()).isNull();
    }

    private static CaseRecordErasure.Plan plan(UUID criminal, WantedLevelHistoryEntryDto charge,
            int jailings, long fines) {
        return new CaseRecordErasure.Plan(criminal, Set.of(charge.changeUuid()), List.of(charge), Set.of(),
                List.of(), charge.newWantedLevel() - charge.previousWantedLevel(), 1, jailings, fines);
    }
}
```

`RecordVoidsTest`: `put` two voids with distinct times and check `newestFirst()` order; `remove`
one and check `find` is empty; `isCaseVoided` is true for a `CASE` void's case and false for a
`CHARGE` void's case.

- [ ] Run `./gradlew test --tests "*VoidSnapshotTest" --tests "*RecordVoidsTest"` and expect FAIL:
  the types do not exist.
- [ ] Implement. `VoidedCharge.of` reads points as `newWantedLevel - previousWantedLevel` and the
  fine through `WantedChargeLedger.fineCentsOf`. `VoidSnapshot.of` sums jailings and fines over the
  plans and takes `released` from the preview; charges keep the preview's order (plan by plan,
  each oldest first). Adjust the `WantedLevelHistoryEntryDtoImp.create` overload used in the test
  to the one that exists with sentence minutes and fine.
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Work out what a void takes off before it takes it`.

Branch `void/1-void-records` ends here.

---

## Task 4: The boot leaves voided cases out, and one case loads alone

**Files:** create `internal/util/database/mapper/LiveCases.java`; modify the seven case mappers
(`InvestigationMapper:32-37`, `MurderInvestigationMapper:28-32`, `FightMapper:30-35`,
`AttackMapper:39-46`, `CorpseClueMapper:65-79`, `ItemClueMapper:34-39`, `DetectiveMapper:36-41`),
`repo/InvestigationSaveModule.java:40`, the seven modules under `repo/modules/`,
`repo/MurderInvestigationPersistenceService.java:721`; test `database/BootLoadQueryCountIT.java`.
**Interfaces:**

```java
/** The SQL that keeps a voided case out of the boot. Joined to `investigations` as `i`. */
final class LiveCases {
    static final String NOT_VOIDED = " AND NOT EXISTS (SELECT 1 FROM `record_voids` v"
            + " WHERE v.`void_kind` = 'CASE'"
            + " AND v.`investigation_unique_identifier` = i.`investigation_unique_identifier`)";
}
// each mapper: selectForType(type) gains LiveCases.NOT_VOIDED; and
@NotNull List<XRow> selectForCase(@Param("id") @NotNull UUID caseId);   // no void filter
// InvestigationSaveModule:
@NotNull CompletableFuture<Loaded> loadOneAsync(@NotNull UUID caseId);
// MurderInvestigationPersistenceService:
public @NotNull CompletableFuture<Optional<MurderInvestigationDto>> loadOneDtoAsync(@NotNull UUID caseId);
```

`InvestigationMapper.selectByType` gains the alias `i` (`FROM investigations i`). `loadOneDtoAsync`
runs every module's `loadOneAsync` the way `loadBuildersAsync` runs `loadAsync` (base first, the
rest together, applied in module order) and builds the one DTO, but does **not** put it in
`storedRows`: a case loaded for review is not one this service saves.

- [ ] Write the failing tests in `BootLoadQueryCountIT`. In `seed()`, after the batches, void the
  last seeded murder and one other, and void a charge of a third:

```java
voidedCase = MURDERS.removeLast();
chargeVoidedCase = MURDERS.getFirst();
database.transaction(session -> {
    RecordVoidMapper voids = session.getMapper(RecordVoidMapper.class);
    voids.insertVoid(new RecordVoidRow(UUID.randomUUID(), "CASE", voidedCase, T0, UUID.randomUUID(),
            "Wrong case", true, 0, 0, 0L));
    voids.insertVoid(new RecordVoidRow(UUID.randomUUID(), "CHARGE", chargeVoidedCase, T0, UUID.randomUUID(),
            "Wrong suspect", true, 0, 0, 0L));
}).join();
```

  `theBootLoadIsOneQueryPerTable` then expects `builders.keySet()` to equal `MURDERS` (which no
  longer holds `voidedCase` and still holds `chargeVoidedCase`) and to not contain `voidedCase`;
  its loop runs over `MURDERS.size()`, with the seeded index kept in a `Map<UUID, Integer>` since
  removal shifts positions. The count of 8 is unchanged. Add:

```java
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
```

- [ ] Run `./gradlew test --tests "*BootLoadQueryCountIT"` (Docker running) and expect FAIL: the
  boot still loads `voidedCase`, and `loadOneDtoAsync` does not exist.
- [ ] Implement the filter, the one-case queries, `loadOneAsync` in each module (same row handling
  as `loadAsync`, its own mapper call) and `loadOneDtoAsync`. `selectForCase` for the base mapper
  also checks `investigation_type = 'MURDER'`, so a case of another type is empty.
- [ ] Run the same command and expect PASS; run `--tests "*MapperStatementsIT"` too, which runs
  every mapper statement.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Leave voided cases out of the boot, and load one case on its own`.

## Task 5: Take a case out of the game without deleting it

**Files:** modify `internal/gameplay/engine/management/InvestigationManagerImp.java:179`; create
`internal/gameplay/investigation/CaseTeardown.java`; modify
`internal/command/admin/InvestigationAdminCommand.java:266-323` to call it; modify
`MurderInvestigationPersistenceService` (expose a domain build without registering, and a
register-from-reinstate); test `internal/gameplay/engine/management/InvestigationManagerImpUnloadTest.java`.
**Interfaces:**

```java
// InvestigationManagerImp (not on the api interface):
public void unloadInvestigation(@NotNull Investigation<?, ?> investigation); // indexes and evaluator, no tombstone
public boolean isDeleted(@NotNull UUID caseId);                            // reads the tombstone set

public final class CaseTeardown {
    public CaseTeardown(@NotNull HomelandSecurity plugin);
    /** Minigame, scene, corpse NPC, emergency reports and progress sessions. Main thread. */
    public void tearDown(@NotNull Investigation<?, ?> investigation);
    /** Deletes the case's rows, with the delayed zombie sweep the command already runs. */
    public @NotNull CompletableFuture<Void> deleteRows(@NotNull UUID caseId);
}

// MurderInvestigationPersistenceService:
/** Builds the case without registering it, saving it, or activating a scene. Main thread. */
public @Nullable MurderInvestigation buildUnregistered(@NotNull MurderInvestigationDto dto);
/** Registers a reinstated case as the boot would, and records its rows as stored. Main thread. */
public void registerReinstated(@NotNull MurderInvestigation investigation, @NotNull MurderInvestigationDto dto);
```

`removeInvestigation` becomes `deletedInvestigationIds.add(id); unloadInvestigation(investigation);`.
`tearDown` moves the body of `deleteInvestigation` between the record erasure and the row delete,
unchanged, so delete and void cannot drift. Progress sessions go in `tearDown`: they are a
detective's working state on a case that is out of play, not evidence of how anyone died.

- [ ] Write the failing test. `InvestigationManagerImp` is built with `mock(HomelandSecurity.class)`
  and `null` persistence; the case is a Mockito mock of `MurderInvestigation` stubbing
  `getUniqueIdentifier`, `getVictim` (a mock `Victim` with a fixed UUID), `getPerpetrators`
  (empty), `getDetectives` (empty) and `getStatus` (`SOLVED`) - whatever `addInvestigation` and
  `removeFromIndexes` read; run it once and stub what it reports missing.

```java
@Test
@DisplayName("an unloaded case is gone from every lookup but not marked deleted")
void anUnloadedCaseIsNotDeleted() {
    manager.addInvestigation(investigation, false);

    manager.unloadInvestigation(investigation);

    assertThat(manager.getInvestigation(CASE)).isEmpty();
    assertThat(manager.getInvestigationsByVictimUniqueIdentifier(VICTIM)).isEmpty();
    assertThat(manager.isDeleted(CASE)).isFalse();
}

@Test
@DisplayName("a removed case is gone and marked deleted, so no later save brings it back")
void aRemovedCaseIsDeleted() {
    manager.addInvestigation(investigation, false);

    manager.removeInvestigation(investigation);

    assertThat(manager.getInvestigation(CASE)).isEmpty();
    assertThat(manager.isDeleted(CASE)).isTrue();
}
```

  Use the manager's real lookup names (`grep -n "public .*get" InvestigationManagerImp.java`).
- [ ] Run `./gradlew test --tests "*InvestigationManagerImpUnloadTest"` and expect FAIL:
  `unloadInvestigation` and `isDeleted` do not exist.
- [ ] Implement the manager methods, `CaseTeardown`, the command change, and the two persistence
  methods (`buildUnregistered` is `toDomainSync`; `registerReinstated` is `storedRows.put` plus
  `registerInvestigation`). Check `buildCorpseSync` spawns nothing - spawning belongs to
  `activateScene` - by reading it; if it does spawn, `buildUnregistered` must not call it and the
  review screen reads the corpse DTO instead. Note which in the commit body.
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Live check (`./gradlew runServer`): `/hs admin investigation delete <case> confirm` still
  removes the scene, the corpse and the rows.
- [ ] Commit: `Take a case out of play without deleting it`.

Branch `void/2-case-loading` ends here.

---

## Task 6: The voider

**Files:** create `internal/gameplay/record/voiding/RecordVoider.java`,
`internal/gameplay/event/CaseVoidedEvent.java`, `ChargeVoidedEvent.java`,
`internal/util/database/repo/RecordVoidStore.java`; modify `HomelandSecurity.java` (build
`RecordVoids` and `RecordVoider` in `lateInit` after the eraser's dependencies, load the voids at
boot before investigations, getters `getRecordVoids()` / `getRecordVoider()` throwing
`IllegalStateException("... is not initialized yet.")` like the rest); test
`database/RecordVoidStoreIT.java`.
**Interfaces:**

```java
public final class RecordVoidStore {
    public RecordVoidStore(@NotNull HomelandDatabase database);
    public @NotNull CompletableFuture<List<RecordVoid>> loadAll();               // with counts
    public @NotNull CompletableFuture<List<VoidedCharge>> charges(@NotNull UUID voidUuid);
    public @NotNull CompletableFuture<Void> write(@NotNull VoidSnapshot snapshot); // one transaction
    public @NotNull CompletableFuture<Integer> markRecordsErased(@NotNull UUID voidUuid);
    public @NotNull CompletableFuture<Integer> delete(@NotNull UUID voidUuid);
}

public final class RecordVoider {
    public record Result(@NotNull RecordVoid recordVoid, @Nullable CaseRecordEraser.Outcome outcome,
            @Nullable Throwable eraseFailure) {}

    /** Steps 2-6 of the spec's order. Completes on the main thread. */
    public @NotNull CompletableFuture<Result> voidCase(@NotNull Player by, @NotNull MurderInvestigation investigation, @NotNull String reason);
    public @NotNull CompletableFuture<Result> voidCharge(@NotNull Player by, @NotNull CriminalRecord record, @NotNull UUID chargeUuid, @NotNull String reason);
    /** Runs the eraser again for a void whose records were not cleared. */
    public @NotNull CompletableFuture<Result> clearRecords(@NotNull Player by, @NotNull RecordVoid recordVoid);
    /** Re-files the snapshot, deletes the void, and for a case brings it back (COLD if it needed a scene). */
    public @NotNull CompletableFuture<Void> reinstate(@NotNull Player by, @NotNull RecordVoid recordVoid);
    /** Hard-deletes a voided case: its rows, and with them its void. */
    public @NotNull CompletableFuture<Void> deleteVoidedCase(@NotNull Player by, @NotNull RecordVoid recordVoid);
}
```

Each event carries strings and ids only, copied at the point it fires: `CaseVoidedEvent(caseId,
voidedBy, reason, chargesErased)`, `ChargeVoidedEvent(criminal, caseId?, wantedPoints, voidedBy,
reason)`. Both fired through an `EventPublisher` given to `RecordVoider`.

Reinstate re-files each `VoidedCharge` through
`CriminalRecord.recordWantedLevelChange(actor, reason, caseId, points, metadata, sentenceMinutes, fineCents)`
with `actor` the reinstating player's UUID and `metadata` `"reinstated:" + voidUuid`, so the wanted
history says where the charge came from. A reinstated case: `loadOneDtoAsync`, `buildUnregistered`,
`setStatus(COLD)` when `getStatus().requiresActiveScene()`, then `registerReinstated`. The status
change fires `case-cold` like any other; that is accurate.

- [ ] Write the failing test: `RecordVoidStoreIT` (Testcontainers, `TestDatabases.withTables`) -
  `write` a `VoidSnapshot` with two charges and distinct values everywhere, `loadAll` returns the
  header with `chargesErased` 2, `charges` returns both in order, `markRecordsErased` returns 1
  and `loadAll` then shows it, `delete` returns 1 and leaves no charges.
- [ ] Run `./gradlew test --tests "*RecordVoidStoreIT"` and expect FAIL: the store does not exist.
- [ ] Implement the store, the events, and `RecordVoider` in the spec's order. Every refusal is a
  failed future with an `IllegalStateException` whose message the dialog shows: not voided /
  already voided (checked against `RecordVoids` and, for a case, `InvestigationManagerImp`),
  nothing to take off (empty preview). A failure writing the void stops before anything else. A
  failure in the eraser completes the result with `eraseFailure` set and `records_erased` left false.
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Void a case or a charge, keeping what it took off`.

## Task 7: Void Case, from the case screen

**Files:** create `internal/gameplay/engine/ui/config/investigation/VoidCaseConfirmMenuSettings.java`,
`VoidCaseConfirmMenuConfig.java`, `ui/dialog/game/investigation/VoidCaseConfirmMenu.java`,
`src/main/resources/game-config/menu-config/investigation/void-case-confirm-menu.yml`; modify
`HomelandSecurity.registerConfigs()` and its getter,
`ui/dialog/game/investigation/MurderInvestigationMenu.java:96-105` (the button),
`api/util/permission/HomelandSecurityPermission.java` (`VOID("homelandsecurity.void")`,
`VOID_REVIEW("homelandsecurity.void.review")`), `paper-plugin.yml` (both nodes, with
descriptions). Check the existing folder name for investigation menus in `ConfigFolder` and use it.

The yml follows `wanted-charge-remove-menu.yml`: title, info text and width, reason label, width
and max length, confirm and cancel labels and widths, and the chat replies - `voided-minimessage`
(placeholders `%case_reference%`, `%charges%`, `%players%`, `%released%`), `failed-minimessage`
(`%error%`), `records-not-cleared-minimessage`, `already-voided-minimessage`, and
`missing-reason-minimessage` shown in the reopened dialog's body. Every key with a comment above it.

The body's placeholders are filled from the preview: `%case_reference%` (`CaseReference`),
`%victim_name%` (`PlayerNames`), `%charges%`, `%players%`, `%jailings%`, `%released%`, `%fines%`
(`Cents.format`), and `%kept_jailings%`, one line per kept jailing from a `kept-jailing-line`
template. A case that touched no record uses `nothing-to-erase-text-minimessage` instead.

- [ ] Automated: `ShippedConfigTest`, `DialogWiringTest` and `ConventionTest` cover the new file,
  the menu and the nodes; no new test. Run `./gradlew test --tests "*ShippedConfigTest" --tests "*DialogWiringTest" --tests "*ConventionTest"`
  after adding the yml and before the record, and expect FAIL (shipped keys not read); then PASS
  once done.
- [ ] Implement: the button is `@Nullable`, built only when the viewer has `VOID`, the case is
  in `InvestigationManagerImp` and not in `RecordVoids`, and the menu is not in review mode (Task
  9 adds the flag; until then always false). The handler re-checks, then runs
  `CaseRecordEraser.preview` and opens the confirmation on the main thread. Confirm re-checks,
  reopens with the missing-reason line on a blank reason, otherwise closes the dialog and calls
  `RecordVoider.voidCase`, reporting the result in chat.
- [ ] Run `./gradlew build`.
- [ ] Live check (`./gradlew runServer`, two accounts or a bot): kill a player to open a case, jail
  the killer, then as a player with `homelandsecurity.void` open the case screen; Void Case shows,
  the confirmation lists one charge, one jailing and one release; a blank reason reopens the
  dialog; a real reason releases the killer, removes the scene and corpse, and the case is gone
  from `/hs search`. Without the node the button is absent.
- [ ] Commit: `Let DHS void a case instead of asking for it to be deleted`.

## Task 8: Void Charge in place of Remove Charge

**Files:** create `ui/config/record/VoidChargeConfirmMenuSettings.java`, `VoidChargeConfirmMenuConfig.java`,
`ui/dialog/game/record/VoidChargeConfirmMenu.java`, `game-config/menu-config/record/void-charge-confirm-menu.yml`;
modify `ui/dialog/game/record/WantedEntryMenu.java:84-134`, `HomelandSecurity.java:472,1329-1334,3377-3382`,
`HomelandSecurityPermission.java:125-128`, `paper-plugin.yml:166-168`; delete
`WantedChargeRemoveMenu.java`, `WantedChargeRemoveMenuSettings.java`, `WantedChargeRemoveMenuConfig.java`,
`wanted-charge-remove-menu.yml`; modify `wanted-entry-menu.yml` (rename `remove-button-*` keys to
`void-button-*` with new text, since a changed label under the same key never reaches existing
servers) and its settings record and config class.

The confirmation's body placeholders: `%player_name%`, `%reason%`, `%points%`, `%sentence%`,
`%fine%`, `%filed%` (`DisplayValues.dateTime`), `%case_reference%` (or the yml's
`filed-by-hand-text`), and the effect, built from the preview's one plan: `%effect%`, joined from
`effect-points-line` (when `wantedPointsToRemove > 0`), `effect-jailing-line` (`jailingsDeleted`),
`effect-kept-line` (each kept jailing), `effect-released-line` (`released > 0`) and
`effect-fine-line` (`fineCentsCancelled > 0`).

- [ ] Automated: the same three wiring tests. `ConventionTest` fails first on the removed node
  still being checked, or declared without a check; `ShippedConfigTest` fails on the renamed keys.
  Run them, expect FAIL, finish, expect PASS.
- [ ] Implement: `WantedEntryMenu.getVoidButton()` is `@Nullable`, built when the viewer has `VOID`
  and `CaseRecordEraser.previewCharge(record, entry.changeUuid())` is not empty; the preview is
  worked out when the screen is built, so `WantedLevelHistoryMenu` and `CustomChargeMenus` pass
  the eraser through. Handler and confirm as in Task 7, calling `RecordVoider.voidCharge`.
- [ ] Run `./gradlew build`.
- [ ] Live check: file a charge with `/wanted create`, open it from `/hs record criminal <player>`,
  View Wanted History; Void Charge shows and the points leave the level. Jail a player for two
  charges, void one: they stay jailed (or are released if its minutes cover the rest) and the
  jailing loses its minutes. A charge settled by `/hs admin wanted clear` shows no button.
- [ ] Commit: `Replace Remove Charge with Void Charge, for served charges too`.

Branch `void/3-voiding` ends here.

---

## Task 9: Review voids

**Files:** create under `ui/dialog/game/audit/`: `VoidedListMenu.java`, `VoidDetailMenu.java`,
`ReinstateVoidConfirmMenu.java`, `DeleteVoidedCaseConfirmMenu.java`; their settings records and
config classes under `ui/config/audit/`; their ymls under `game-config/menu-config/audit/` (check
the folder `AdminSearchMenu`'s file is in and use it); `internal/command/VoidedCommand.java`;
modify `registerConfigs()`, `registerCommands()`, `AdminSearchMenu.java` (a `@Nullable` Voided
button for `VOID_REVIEW`), `MurderInvestigationMenu.java` (a `reviewMode` constructor flag carried
to every sub-screen it opens: suspects, clues, attacks, steps, scene, replay; in review mode
claim, close, drop, charge and void are `null`).

- **`VoidedListMenu`** pages `RecordVoids.newestFirst()` with `items-per-page` from its yml, as
  `AdminSearchResultMenu` does. A row's label is `row-label-minimessage`
  (`%kind%`, `%case_reference%` or `filed-by-hand-text`, `%date%`, and `%not_cleared%` from
  `not-cleared-marker` when `recordsErased` is false); its tooltip `row-tooltip-minimessage`
  (`%player_or_victim%`, `%voided_by%`, `%reason%`, `%charges%`).
- **`VoidDetailMenu`** reads `RecordVoidStore.charges` before opening, then lists them from a
  `charge-line` template. Buttons: Open Case (`null` when `caseId` is null); Reinstate; Clear
  Records (`null` unless `recordsErased` is false); Delete (`null` unless `kind` is `CASE` and the
  viewer has `ADMIN_TOOLS`); Back to the list on the page it was on.
- **Open Case** for a `CASE` void: `loadOneDtoAsync`, `buildUnregistered`, open
  `MurderInvestigationMenu` with `reviewMode` true. For a `CHARGE` void: the live case from the
  manager, `reviewMode` true; if the case is no longer loaded, load it as for a `CASE` void.
- Every handler re-checks `VOID_REVIEW` and that `RecordVoids.find` still has the void; a stale
  click closes the dialog and says so in chat (`stale-minimessage`).

- [ ] Automated: the wiring tests, as before. Expect FAIL with the ymls in and the records not
  yet reading them; PASS when done.
- [ ] Run `./gradlew build`.
- [ ] Live check: after Tasks 7-8's checks, `/hs voided` lists the case void and the charge void.
  Open the case void's case: the screen shows no claim, close, drop or void; replay runs and shows
  the fight. Reinstate the charge void: the points are back with today's date. Reinstate the case
  void: it is back in `/hs search` as `COLD` and its charges are back. Void another case and
  Delete it as an admin: it is gone from the list and from the database. As a player with only
  `homelandsecurity.void.review`, Delete is absent.
- [ ] Commit: `Review voided cases and charges in game`.

## Task 10: Tell Discord about voids

**Files:** modify `internal/service/integration/discord/WebhookEvent.java` (two constants; update the
class comment, which says nothing names a suspect, to name `CHARGE_VOIDED` beside
`CASE_SUSPECTS_NAMED`), `DiscordWebhookListener.java` (two handlers), the record that reads the
`events:` templates, `game-config/notification-config/discord-webhooks-config.yml` (two template
entries); test `internal/service/integration/discord/WebhookMessageTest.java`.

Templates: `case-voided` - placeholders `%case_reference%`, `%voided_by%`, `%reason%`, `%charges%`.
`charge-voided` - `%player_name%`, `%points%`, `%case_reference%` (empty for a charge filed by
hand), `%voided_by%`, `%reason%`; its comment says it names the player, staff only, as
`case-suspects-named`'s does.

- [ ] Write the failing test in `WebhookMessageTest`, in the file's existing style: render each new
  template with a reason holding `**bold** @everyone` and check the output escapes it and carries
  an empty `allowed_mentions`.
- [ ] Run `./gradlew test --tests "*WebhookMessageTest" --tests "*ShippedConfigTest"` and expect
  FAIL: the events do not exist.
- [ ] Implement; the handlers copy strings off the event and go through `post(...)` like
  `onPlayerJailed`, with names from `PlayerNames` and `DiscordMarkdown.escape` on the reason.
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Post voids to Discord`.

## Task 11: Document voiding

**Files:** modify `CLAUDE.md` (a **Voiding** section after **Fines and debt**: a void is the eraser
plus a kept case and a snapshot; the boot filter in every case mapper and why; one-case loads are
for review only; Remove Charge is gone and `removeCharge` stays in `api/`; reinstate re-files with
today's date); `TESTING.md` (the live checks of Tasks 7-9 in its manual checklist).

- [ ] Run `./gradlew build`.
- [ ] Commit: `Document voiding`.

Branch `void/4-review` ends here.
