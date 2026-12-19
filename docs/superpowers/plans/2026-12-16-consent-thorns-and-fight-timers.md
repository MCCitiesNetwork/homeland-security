# Consent, Thorns, and fight timers Implementation Plan

**Goal:** A consenting player who strikes back is not charged, Thorns is nobody's attack, and every
player sees when a fight or duel is on, how long it has left, and when it ends.
**Spec:** `docs/superpowers/specs/2026-12-16-consent-thorns-and-fight-timers-design.md`

Shipped as a `gh stack` of four branches, each green on `./gradlew build` by itself:

| Branch | Tasks |
|---|---|
| `fairplay/1-lawfulness` | 1 to 5: the reason, V13, the consent fix, the fences, the audit |
| `fairplay/2-thorns` | 6 |
| `fairplay/3-fight-bars` | 7 and 8 |
| `fairplay/4-after-death` | 9 |

Task 10 (live tests) and task 11 (`CLAUDE.md`) land on the branch whose code they cover; they are
listed apart so they are not forgotten.

Paths below shorten `com/minecraftcitiesnetwork/homelandsecurity` to `…`:

- `API` = `api/src/main/java/…`
- `CORE` = `core/src/main/java/…`
- `PLUGIN` = `platform/paper-plugin/src/main/java/…`
- `TEST` = `platform/paper-plugin/src/test/java/…`
- `RES` = `platform/paper-plugin/src/main/resources`

One decision the spec left open is settled here: **an unrecognised value in `Attack.lawfulness`**
(nothing writes one) reads as `CRIME`, as a NULL does. It is the reading that charges as before
V9, so a corrupt row can never clear anybody.

One deviation from the spec, recorded in task 7's commit and in the spec: **the bars are pulled, not
pushed.** `FightBars` asks `DuelManager` and `CombatState` once a second, and treats a bar that was
shown last second and is not now as an end. That catches every way a fight or duel ends (time,
death, interruption, `/duel end`, quit, a fight going stale) with no hook in `DuelManager`. The spec's
"`DuelManager` hands it duel start and end" is changed to this in the same commit.

---

## Task 1: A hit carries why it was no crime

Everything that held a `boolean lawful` holds a `Lawfulness`. Behaviour does not change in this task:
every reader still asks `wasLawful()`, which is `lawfulness() != CRIME`. The column stays a boolean
until task 2 (`true` reads as `UNKNOWN`).

**Files:**
- Create `API/api/investigation/fight/Lawfulness.java`
- Modify `API/api/investigation/fight/AttackDto.java` (`wasLawful`, line 61), `RecordedAttack.java`
  (lines 48, 95-106, 153)
- Modify `CORE/investigation/attribution/CrimeScope.java`
- Modify `CORE/investigation/hazard/HazardBlame.java` (`Contact`, `contact`), `LastingHarm.java`
  (`Applied`, both `apply` methods, lines 86-157)
- Modify `CORE/investigation/fight/AttackRowMapper.java` (lines 69, 123-128)
- Modify `CORE/investigation/attribution/SelfDefenceResolver.java:220` (`answers(..., false)` becomes
  `Lawfulness.CRIME`)
- Modify `PLUGIN/investigation/fight/LawfulHits.java`, `FightRecorder.java` (`LastHit` line 74,
  `Charged` line 196, lines 217, 238, 241, 347, 502, 552-575), `MissedShots.java` (71, 87-93),
  `LastingHarmListener.java:261`
- Modify `PLUGIN/investigation/DeathInvestigationListener.java:143`
- Modify `PLUGIN/paper/HomelandSecurity.java:2118`
- Modify `TEST/fixtures/Fights.java` (`lawfulAttack`, `thornsFor`, `petAttack`)
- Test `TEST/investigation/attribution/CrimeScopeTest.java`

**Interfaces:**

```java
// api.investigation.fight
public enum Lawfulness {
    /** A crime as it landed. */
    CRIME,
    /** Between two duellists, or in the grace after their duel was interrupted. Opens no exchange. */
    DUEL,
    /** The victim had consented to being killed. */
    CONSENT,
    /** The victim was in a world or region that opens no case. */
    PLACE,
    /** Lawful, stored before the reason was kept (V9 to V12). Read per pair: see Openers. */
    UNKNOWN;

    public boolean isLawful() { return this != CRIME; }
}

// AttackDto
default @NotNull Lawfulness lawfulness() { return Lawfulness.CRIME; }
default boolean wasLawful() { return lawfulness().isLawful(); }

// RecordedAttack
public void answers(@NotNull UUID answeringAttacker, @NotNull UUID answeringVictim, @NotNull Lawfulness lawfulness)
public void answeredByNobody(@NotNull UUID answeringVictim, @NotNull Lawfulness lawfulness)
@Override public @NotNull Lawfulness lawfulness()

// CrimeScope
public @NotNull Lawfulness judge(@NotNull UUID victim, @NotNull UUID victimSide, @NotNull UUID killer, @NotNull Location where)

// LawfulHits
@NotNull Lawfulness lawfulness(@NotNull UUID victim, @NotNull UUID answeringVictim, @NotNull UUID answeringAttacker, @NotNull Location where);

// FightRecorder
public record LastHit(@NotNull Optional<UUID> answeringAttacker, boolean written, @NotNull Lawfulness lawfulness)

// HazardBlame
public record Contact(@NotNull UUID attacker, byte @NotNull [] causeBytes, long tick, @NotNull Lawfulness lawfulness, int attackerLife)
public void contact(@NotNull UUID victim, @NotNull UUID attacker, byte @NotNull [] causeBytes, long tick, @NotNull Lawfulness lawfulness, int attackerLife)

// LastingHarm.Applied: the boolean lawful component becomes @NotNull Lawfulness lawfulness, and both
// apply methods take a Lawfulness in its place.
```

`JudgedHits.judged(UUID, UUID, boolean)` keeps its boolean: `FightRecorder` passes
`lawfulness.isLawful()`. A duel cares only whether the hit was a crime.

- [ ] Write the failing test, in `CrimeScopeTest`:

```java
@Test
@DisplayName("a hit says why it is no crime, and a duel wins over consent")
void judgeNamesTheReason() {
    UUID alice = Players.ALICE, bob = Players.BOB;
    World world = Mockito.mock(World.class);
    Location where = new Location(world, 0, 64, 0);

    CrimeScope consent = new CrimeScope(w -> true, bob::equals, (a, b) -> false, l -> true);
    CrimeScope duel = new CrimeScope(w -> true, bob::equals, (a, b) -> true, l -> true);
    CrimeScope world0 = new CrimeScope(w -> false, id -> false, (a, b) -> false, l -> true);
    CrimeScope region = new CrimeScope(w -> true, id -> false, (a, b) -> false, l -> false);
    CrimeScope crime = new CrimeScope(w -> true, id -> false, (a, b) -> false, l -> true);

    Assertions.assertThat(consent.judge(bob, bob, alice, where)).isEqualTo(Lawfulness.CONSENT);
    Assertions.assertThat(duel.judge(bob, bob, alice, where)).isEqualTo(Lawfulness.DUEL);
    Assertions.assertThat(world0.judge(bob, bob, alice, where)).isEqualTo(Lawfulness.PLACE);
    Assertions.assertThat(region.judge(bob, bob, alice, where)).isEqualTo(Lawfulness.PLACE);
    Assertions.assertThat(crime.judge(bob, bob, alice, where)).isEqualTo(Lawfulness.CRIME);
    Assertions.assertThat(crime.isCrime(bob, bob, alice, where)).isTrue();
    Assertions.assertThat(consent.isCrime(bob, bob, alice, where)).isFalse();
}
```

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*CrimeScopeTest"` and expect FAIL: `judge`
  and `Lawfulness` do not exist (compile error).
- [ ] Implement:
  - `Lawfulness` as above, with Javadoc on the enum saying what each value does to an exchange.
  - `AttackDto`: the two defaults above. Javadoc on `wasLawful` keeps its "nobody's to answer for"
    wording; Javadoc on `lawfulness` says only `DUEL` opens no exchange, and points at `Openers`
    in words (the api cannot link to core).
  - `RecordedAttack`: `private volatile @NotNull Lawfulness lawfulness = Lawfulness.CRIME;` replaces
    `lawful`; the `wasLawful` override is deleted, `lawfulness()` overrides.
  - `CrimeScope.judge`:

    ```java
    public @NotNull Lawfulness judge(@NotNull UUID victim, @NotNull UUID victimSide, @NotNull UUID killer, @NotNull Location where) {
        World world = where.getWorld();
        if (world != null && !investigationWorld.test(world)) {
            return Lawfulness.PLACE;
        }
        // A duel first: it is the one reason that opens no exchange, so it wins when consent holds too.
        if (duelling.test(victimSide, killer)) {
            return Lawfulness.DUEL;
        }
        if (consentedToBeingKilled.test(victim)) {
            return Lawfulness.CONSENT;
        }
        return regionOpensCases.test(where) ? Lawfulness.CRIME : Lawfulness.PLACE;
    }

    public boolean isCrime(@NotNull UUID victim, @NotNull UUID victimSide, @NotNull UUID killer, @NotNull Location where) {
        return judge(victim, victimSide, killer, where) == Lawfulness.CRIME;
    }
    ```

    The class comment's list gets the reason each item is stored as. `isCrimeWithNoKiller` and the
    three-argument `isCrime` are unchanged.
  - `LawfulHits`: renamed method `lawfulness`, `NONE = (_, _, _, _) -> Lawfulness.CRIME`.
    `HomelandSecurity:2118`: `crimeScope().judge(victim, answeringVictim, answeringAttacker, where)`.
  - `FightRecorder.describe(...)`: `@NotNull Optional<Lawfulness> knownLawfulness`; the fallback asks
    `lawful.lawfulness(...)` and defaults to `CRIME` when nobody answers. The "not told again" test
    at line 572 becomes `!(lawfulness.isLawful() && knownLawfulness.isPresent())`, and the duel is
    told `lawfulness.isLawful()`. The own-hit `LastHit` at line 558 is written with `CRIME`. `Charged`,
    the `Contact` and `Applied` reads at 217, 238, 241 and 347 pass the `Lawfulness` on.
  - `MissedShots.isLawful` becomes `lawfulness(...)`, returning `Lawfulness.CRIME` for `NONE` and when
    the near point is gone.
  - `LastingHarmListener:261` passes `lawful.lawfulness(...)`.
  - `DeathInvestigationListener:143`: `lastHit.map(hit -> hit.lawfulness().isLawful()).orElse(false)`.
  - `AttackRowMapper`: line 69 writes `described ? attack.wasLawful() : null`, unchanged for now; line
    123 reads `Boolean.TRUE.equals(row.lawful()) ? Lawfulness.UNKNOWN : Lawfulness.CRIME`.
  - `Fights`: `lawfulAttack(attacker, victim, damage, wasLethal, Lawfulness)`. `lawfulHitFor`,
    `lawfulKillFor` and `lawfulPetBite` pass `Lawfulness.DUEL`: every test that uses them is about a
    duel. `thornsFor` and the other `answers(..., false)` pass `CRIME`. Add, for task 3:

    ```java
    /** A hit on somebody who had consented to being killed: lawful, and it opens the exchange. */
    public Fights consentHitFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, false, Lawfulness.CONSENT);
    }

    /** A lawful hit stored before the reason was kept (V9 to V12). */
    public Fights unknownHitFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, false, Lawfulness.UNKNOWN);
    }
    ```

  - Every other test call of `answers(..., true|false)` or `answeredByNobody(..., boolean)` (37 of
    them, `grep -rn "answers(\|answeredByNobody(" platform/paper-plugin/src/test`), and every caller of
    `lawfulHitFor`, `lawfulKillFor` and `lawfulPetBite`, is classified one by one from its test's name
    and comment, never by a blanket rule: `false` is `CRIME`; `true` in a test about a duel is `DUEL`,
    about consent `CONSENT`, about a world or region `PLACE`. A consent- or place-shaped test that
    calls `lawfulHitFor` moves to `consentHitFor` or `lawfulAttackFor(..., PLACE)` here, so task 3's
    red step shows its expectation flip instead of hiding it. List the classification in the commit
    message body.
  - Test `LawfulHits` lambdas: `HazardRecordingTest:113` answers
    `lawfulPairs.contains(...) ? Lawfulness.DUEL : Lawfulness.CRIME` (its uses at 858 and 912 are a
    duel's knock and landing; read both before deciding). `MissedShotsTest` and `ShotIntentTickerTest`
    pass `LawfulHits.NONE` and need nothing.
  - `AttackRowMapperTest:127,287,315` keep their `wasLawful()` assertions and add one on
    `lawfulness()` (`UNKNOWN` for a stored `true` in this task).
  - `CountedHit` extends `RecordedWeaponAttack` and overrides neither `wasLawful` nor `lawfulness`,
    so it inherits the new field; no test double stubs `wasLawful` (checked: the only test reads are
    assertions and the two fence guards of task 4).
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`. Expect `SignatureConventionTest`, `ConventionTest` and `:api:javadoc` green.
- [ ] Commit: `Record why a hit was no crime: a duel, consent or the place`

## Task 2: Store the reason (V13)

**Files:**
- Create `core/src/main/resources/sql/migrations/V13__store_why_a_hit_was_no_crime.sql`
- Modify `CORE/database/HomelandSecuritySchemaMigrator.java:84` (add step 13)
- Modify `core/src/main/resources/schema/tables.sql:137`
- Modify `CORE/investigation/fight/AttackEntity.java:52,98`, `MariaAttackMapper.java:26,36,41,77,108`,
  `AttackRowMapper.java:69,123`
- Modify `docs/database/V10-rollback.sql` (a V13 block before the V12 block, and the header)
- Modify `platform/paper-plugin/src/test/resources/schema/expected-schema.sql`, `migration-checksums.txt`
- Modify `TEST/wiring/MigrationsTest.java:299` (`ADDED_AFTER_V10`)
- Modify `TEST/database/SchemaLifeOfAHitIT.java:80` (`MAX(version)` is now 13)
- Create `TEST/database/SchemaLawfulnessIT.java`
- Modify `TEST/database/AttackPersistenceIT.java` (round trip)

**Interfaces:** `AttackEntity` component `@Nullable String lawfulness` replaces `@Nullable Boolean lawful`,
in the same position.

- [ ] Write the failing test, `SchemaLawfulnessIT`, a copy of `SchemaLifeOfAHitIT`'s fixture (container,
  `resetSchema`, `boot`, `migrate`, `attackTable`, `column`, `connect`), with:

```java
private static final String V13 = "sql/migrations/V13__store_why_a_hit_was_no_crime.sql";

@Test
@DisplayName("a database from before V13 keeps each hit's answer: not lawful is a crime, lawful is unknown, unsaid stays unsaid")
void theReasonIsFilledFromTheOldColumn() throws Exception {
    boot();
    String fresh = attackTable();
    resetSchema();

    asItWasBeforeV13();
    insertHit("10000000-0000-4000-8000-000000000001", "0");
    insertHit("10000000-0000-4000-8000-000000000002", "1");
    insertHit("10000000-0000-4000-8000-000000000003", "NULL");
    migrate();

    Assertions.assertThat(attackTable()).isEqualTo(fresh);
    try (Connection connection = connect()) {
        Assertions.assertThat(column(connection,
                "SELECT IFNULL(`lawfulness`, 'NULL') FROM `Attack` ORDER BY `uniqueIdentifier`"))
                .containsExactly("CRIME", "UNKNOWN", "NULL");
        Assertions.assertThat(column(connection,
                "SELECT COLUMN_NAME FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()"
                        + " AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'lawful'")).isEmpty();
    }
}

@Test
@DisplayName("run again, it changes nothing")
void aSecondRunDoesNothing() throws Exception {
    boot();
    String once = attackTable();
    try (Connection connection = connect()) {
        SqlScripts.run(connection, Modules.mainResource(V13));
    }
    Assertions.assertThat(attackTable()).isEqualTo(once);
}

@Test
@DisplayName("run before the tables exist, it does nothing and fails nothing")
void aDatabaseWithNoTablesIsLeftAlone() throws Exception {
    try (Connection connection = connect()) {
        Assertions.assertThatCode(() -> SqlScripts.run(connection, Modules.mainResource(V13))).doesNotThrowAnyException();
    }
}

@Test
@DisplayName("the undo puts the boolean back: a crime is false, every reason is true")
void theUndoPutsTheBooleanBack() throws Exception {
    boot();
    insertReason("10000000-0000-4000-8000-000000000001", "'CRIME'");
    insertReason("10000000-0000-4000-8000-000000000002", "'CONSENT'");
    insertReason("10000000-0000-4000-8000-000000000003", "NULL");
    try (Connection connection = connect()) {
        SqlScripts.run(connection, Modules.root().resolve("docs/database/V10-rollback.sql"));
        Assertions.assertThat(column(connection,
                "SELECT IFNULL(`lawful`, 'NULL') FROM `attacks` ORDER BY `unique_identifier`"))
                .containsExactly("0", "1", "NULL");
    }
}

/** A server that has run V1 to V12: the boolean, and 13 not recorded. */
private static void asItWasBeforeV13() throws Exception {
    boot();
    try (Connection connection = connect(); Statement statement = connection.createStatement()) {
        statement.execute("ALTER TABLE `Attack` ADD COLUMN `lawful` BOOLEAN NULL AFTER `answeringVictimUuid`");
        statement.execute("ALTER TABLE `Attack` DROP COLUMN `lawfulness`");
        statement.execute("DELETE FROM `" + HomelandSecuritySchemaMigrator.VERSION_TABLE + "` WHERE `version` = 13");
    }
}
```

`insertHit(id, lawful)` and `insertReason(id, lawfulness)` insert one `Investigation` row (once, with
`INSERT IGNORE`) and one `Attack` row as `SchemaLifeOfAHitIT.insertAHitFromBefore` does, with
`answeringVictimUuid` set to BOB and the given value in `lawful` or `lawfulness`. The rollback test
reads `attacks` and `unique_identifier`, the names V10's undo puts back; check the first lines of the
rollback's V10 section for the exact names before running.

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SchemaLawfulnessIT"` (Docker running) and
  expect FAIL: the V13 file does not exist.
- [ ] Implement:
  - `V13__store_why_a_hit_was_no_crime.sql`, in V12's shape: a header comment saying what the
    column holds, the five values and why old lawful rows become `UNKNOWN` (the reason was never
    kept; the rules infer it per pair), and that it is safe in the three states. Then three guarded
    steps, each `SET @x := (...) AND (table exists)`, `SET @statement := IF(@x, '...', 'DO 0')`,
    `PREPARE` / `EXECUTE` / `DEALLOCATE`:
    1. where `Attack` exists and has no `lawfulness`:
       ``ALTER TABLE `Attack` ADD COLUMN `lawfulness` VARCHAR(16) NULL AFTER `answeringVictimUuid` ``
    2. where `Attack` has `lawful`:
       ``UPDATE `Attack` SET `lawfulness` = IF(`lawful`, ''UNKNOWN'', ''CRIME'') WHERE `lawful` IS NOT NULL``
    3. where `Attack` has `lawful`: ``ALTER TABLE `Attack` DROP COLUMN `lawful` ``
  - `STEPS`: `new MigrationStep(13, "Keep why a hit was no crime: a duel, consent or the place", "V13__store_why_a_hit_was_no_crime.sql")`.
  - `tables.sql:137`: `` `lawfulness` VARCHAR(16), `` in place of `` `lawful` BOOLEAN, ``.
  - `AttackEntity`, `MariaAttackMapper`: the column and component renamed, `@Arg(column = "lawfulness", javaType = String.class)`.
  - `AttackRowMapper`: writes `described ? attack.lawfulness().name() : null`; reads

    ```java
    /** The reason a row stored. NULL is before V9, and anything nothing writes reads as a crime. */
    private static @NotNull Lawfulness lawfulnessOf(@NotNull AttackEntity row) {
        String stored = row.lawfulness();
        return Arrays.stream(Lawfulness.values())
                .filter(value -> value.name().equals(stored))
                .findFirst()
                .orElse(Lawfulness.CRIME);
    }
    ```

  - `V10-rollback.sql`: the header names V13 first. A block before the V12 block, guarded on
    `lawfulness` being there: add `lawful BOOLEAN NULL AFTER answeringVictimUuid` where it is not,
    `UPDATE Attack SET lawful = IF(lawfulness IS NULL, NULL, lawfulness <> 'CRIME')`, drop `lawfulness`.
    The version delete already takes `>= 10`.
  - `expected-schema.sql`: the `Attack` line as in `tables.sql`. `migration-checksums.txt`: a line for
    V13, its sha256 from `shasum -a 256 core/src/main/resources/sql/migrations/V13__*.sql`.
  - `MigrationsTest.ADDED_AFTER_V10`: `Attack` gains `"lawfulness"`, and the before-V10 fixtures'
    `lawful` is left out on that side (the comment becomes "V12's, and V13's reason in place of
    `lawful`"). Read `columnsBeforeLaterSteps` and its caller before editing; the two sides must
    compare equal again.
  - `SchemaLifeOfAHitIT:80`: `containsExactly("13")`.
  - `AttackPersistenceIT`: the round-trip fixture answers its hit with `Lawfulness.CONSENT`, a value
    no default produces, and asserts it reads back.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SchemaLawfulnessIT" --tests "*SchemaRenameIT" --tests "*SchemaLifeOfAHitIT" --tests "*AttackPersistenceIT" --tests "*MigrationsTest" --tests "*SchemaSnapshotTest" --tests "*DatabaseMappersTest"` and expect PASS.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Keep why each hit was no crime in the database`

## Task 3: A consent or place hit opens the fight

The fix for the report. One rule, `Openers`, says whether a hit opens an exchange, and everything that
read `wasLawful()` to answer that reads it instead. Blame (`CaseAttribution.answerableFor`) keeps
`wasLawful()`: a lawful hit stays nobody's to answer for.

**As built:** `Openers` is in `CORE/investigation/fight`, beside `PetFights`, since `fight` must not
depend on `attribution` (attribution already depends on fight). The telling tests are in
`StepInTellingTest`, which drives `FightStartNotifications` through routing with a mocked server;
`FightStartNotifications.tells(blow)` is the one check at both places.

**Files:**
- Create `CORE/investigation/fight/Openers.java`
- Modify `CORE/investigation/attribution/SelfDefenceResolver.java` (`byTheDeceased` 649, `by` 659,
  `killingOf` and the `Killing` record, the four callers 496, 570, 584, 620, and the `PetFights`
  calls 385, 413-426)
- Modify `CORE/investigation/fight/PetFights.java` (`carriedInto` 48, `livesOfThePetsFight` 70,
  `fightsOf` 139, `everyCarry` 172, `isBetweenTheTwo` 225)
- Modify `CORE/investigation/fight/FightDtoImp.java` (`recordExchangedPair` 270, `continuesAPetsFight`
  231, `carriesOn`, `addAttack`, the constructor at 111, `replayExchanges` 400)
- Modify `CORE/investigation/fight/FightPrune.java` (its `PetFights` calls)
- Modify `CORE/record/audit/CaseAudit.java:91-92`
- Modify `PLUGIN/investigation/fight/FightStartNotifications.java:89,283`
- Modify `RES/game-config/duel-config.yml` comment on `end-when-interrupted` (unchanged meaning, say
  "a crime where it lands" still)
- Test `TEST/investigation/attribution/SelfDefenceResolverTest.java`, `TEST/investigation/attribution/OpenersTest.java`,
  `TEST/investigation/fight/FightStartNotificationsTest.java`

**Interfaces:**

```java
package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

/**
 * Whether a hit opens an exchange: says who struck first, starts a fight, tells anybody, carries a
 * pet's fight on. A crime does; so does a hit on somebody who consented, or in a place that makes no
 * case, since neither makes the one struck the aggressor when they answer. A duel's hit does not.
 * A lawful hit stored before the reason was kept is read per pair: a duel when the other side also
 * landed one, consent when not.
 */
public final class Openers {
    /** For a fight that holds only hits recorded with their reason: a live one. */
    public static final @NotNull Openers BY_REASON;
    public static @NotNull Openers of(@NotNull Collection<? extends AttackDto> attacks);
    public void note(@NotNull AttackDto attack);   // for FightDtoImp as hits are added; BY_REASON refuses it
    public boolean opens(@NotNull AttackDto attack);
}

// SelfDefenceResolver
public static boolean byTheDeceased(@NotNull AttackDto attack, @NotNull UUID deceased, @NotNull Openers openers)

// PetFights: every public method that reads attacks takes @NotNull Openers openers last
public static @NotNull OptionalInt carriedInto(..., long lullMillis, @NotNull Openers openers)
public static @NotNull IntStream livesOfThePetsFight(..., @NotNull Openers openers)
public static @NotNull List<PetFight> fightsOf(@NotNull AttackDto attack, @NotNull Openers openers)
public static @NotNull Carries everyCarry(@NotNull List<AttackDto> attacks)   // builds Openers.of(attacks) itself
```

`Openers` body:

```java
private final @Nullable Set<List<UUID>> unknownDirections;   // null for BY_REASON

public boolean opens(@NotNull AttackDto attack) {
    return switch (attack.lawfulness()) {
        case CRIME, CONSENT, PLACE -> true;
        case DUEL -> false;
        case UNKNOWN -> attack.answeringAttacker()
                .map(by -> unknownDirections == null
                        || !unknownDirections.contains(List.of(attack.answeringVictim(), by)))
                .orElse(true);
    };
}

public void note(@NotNull AttackDto attack) {
    if (unknownDirections == null) {
        throw new IllegalStateException("BY_REASON reads a live fight; it notes nothing");
    }
    if (attack.lawfulness() == Lawfulness.UNKNOWN) {
        attack.answeringAttacker().ifPresent(by -> unknownDirections.add(List.of(by, attack.answeringVictim())));
    }
}
```

`of` makes a new instance and notes each hit: one pass, reading `lawfulness()` once per hit, so
`MayStepInCostTest` and `FightPruneCostTest` keep their bounds.

Where each is built:
- `SelfDefenceResolver`: once per judgement, in `killingOf`, kept on the `Killing` record
  (`@NotNull Openers openers`), and handed to every `byTheDeceased`, `by` and `PetFights` call.
  `mayStepIn` and `mayDefendThemselves` reach it through the same `killingOf`.
- `FightDtoImp`: a field `private final @NotNull Openers openers = Openers.of(List.of());`, noted in
  `addAttack` before `recordExchangedPair` and in the constructor's loop; carried copies note theirs.
  `recordExchangedPair` returns early on `!openers.opens(attackDto)`. `continuesAPetsFight` builds
  `Openers.of(withIt)` (it already copies the list) and passes it to `carriesOn`.
- `FightPrune` / `PetFights.everyCarry`: `Openers.of(attacks)` once per prune.
- `CaseAudit:91-92`: `Openers openers = Openers.of(attacks)` once per case, passed to `byTheDeceased`.
- `FightStartNotifications:89,283`: `!Openers.BY_REASON.opens(opening)` in place of
  `opening.wasLawful()`. A live fight's hits always carry their reason.

- [ ] Write the failing tests, in `SelfDefenceResolverTest`:

```java
@Test
@DisplayName("a player who consented to being killed and struck back was defending themselves")
void aConsentingPlayerWhoStrikesBackIsDefending() {
    // The report: BOB had consent on. ALICE attacked him, he hit back and killed her.
    FightDto fight = Fights.fight()
            .consentHitFor(Players.ALICE, Players.BOB, 4.0D)
            .melee(Players.BOB, Players.ALICE)
            .kill(Players.BOB, Players.ALICE)
            .build();

    Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
    Assertions.assertThat(SelfDefenceResolver.isSelfDefence(fight, Players.ALICE, RULE)).isTrue();
}

@Test
@DisplayName("a hit in a place that makes no case still opens the exchange it carries out of")
void aPlaceHitOpensTheExchange() {
    FightDto fight = Fights.fight()
            .lawfulAttackFor(Players.ALICE, Players.BOB, 4.0D, Lawfulness.PLACE)
            .melee(Players.BOB, Players.ALICE)
            .kill(Players.BOB, Players.ALICE)
            .build();

    Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
}

@Test
@DisplayName("stored before the reason: lawful one way only reads as consent")
void anUnknownOneSidedHitReadsAsConsent() {
    // A fight as production stores it: the attacker's hits lawful, the defender's not.
    FightDto fight = Fights.fight()
            .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
            .melee(Players.BOB, Players.ALICE)
            .kill(Players.BOB, Players.ALICE)
            .build();

    Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isTrue();
}

@Test
@DisplayName("stored before the reason: lawful both ways reads as a duel, and the kill after it is charged")
void anUnknownTwoSidedHitReadsAsADuel() {
    FightDto fight = Fights.fight()
            .unknownHitFor(Players.ALICE, Players.BOB, 4.0D)
            .unknownHitFor(Players.BOB, Players.ALICE, 4.0D)
            .melee(Players.BOB, Players.ALICE)
            .kill(Players.BOB, Players.ALICE)
            .build();

    Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
}

@Test
@DisplayName("a one-sided duel is still a duel: the kill after it ends is charged")
void aOneSidedDuelOpensNothing() {
    FightDto fight = Fights.fight()
            .lawfulHitFor(Players.ALICE, Players.BOB, 4.0D)   // DUEL
            .melee(Players.BOB, Players.ALICE)
            .kill(Players.BOB, Players.ALICE)
            .build();

    Assertions.assertThat(SelfDefenceResolver.wasDefending(fight, Players.ALICE, Players.BOB, RULE)).isFalse();
}
```

Add to `Fights`: `public Fights lawfulAttackFor(UUID attacker, UUID victim, double damage, Lawfulness why)`
(`lawfulAttack(..., false, why)`). `OpenersTest`: `BY_REASON` opens `CRIME`, `CONSENT`, `PLACE`,
`UNKNOWN` and not `DUEL`; `of` reads one-sided `UNKNOWN` as opening and two-sided as not; `BY_REASON.note`
throws. `FightStartNotificationsTest`: a first exchange opened by a `CONSENT` hit tells the attacker
`fight.attacker-started` and the victim `fight.started-victim` (copy the shape of its existing crime
test; the opposite assertion for a `DUEL` opening already exists as the lawful case).

- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SelfDefenceResolverTest" --tests "*OpenersTest" --tests "*FightStartNotificationsTest"`
  and expect FAIL: `aConsentingPlayerWhoStrikesBackIsDefending`, `aPlaceHitOpensTheExchange`,
  `anUnknownOneSidedHitReadsAsConsent` and the notification test, because every lawful hit is skipped.
- [ ] Implement as in Interfaces above. In `SelfDefenceResolver`, `byTheDeceased` and `by` replace
  `!attack.wasLawful()` with `openers.opens(attack)`; their Javadoc says a duel's blow starts nothing
  and a consent or place blow does, and why (the spec's "Why consent and place count").
  `PetFights.fightsOf`, `everyCarry` and `isBetweenTheTwo` the same.
  - **Decided (user, 2026-12-16): a `PLACE` opening tells nobody.** It opens the exchange for
    judgement, but `FightStartNotifications` stays silent for it, since nothing there is a crime and
    a promise there tells nothing true: `opening.lawfulness() == Lawfulness.PLACE ||
    !Openers.BY_REASON.opens(opening)` at 89 and 283. A `FightStartNotificationsTest` case holds a
    `PLACE` opening silent. The fight bar still shows: the player is in combat.
  - Live expectation that flips, by the agreed design: `pvp-brawls.spec.ts:584` ("killing somebody who
    consented ... tells nobody to defend him") now sees `You started a fight` and `is attacking you`.
    Rename it and assert the lines (task 10).
- [ ] Run the same command and expect PASS. Then the whole attribution and fight packages:
  `./gradlew :platform:paper-plugin:test --tests "*.attribution.*" --tests "*.fight.*" --tests "*CaseAuditTest"`.
  Every existing lawful test passes unchanged, since `lawfulHitFor` is `DUEL`.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Let a player who consented to being killed defend themselves`

## Task 4: The fences draw a reason for each lawful hit

**Files:** Modify `TEST/investigation/attribution/SelfDefenceFencesTest.java` (lines 39, 153, 179,
569, 578, 686, 776-782).

- [ ] Write the failing change: the generator's `"lawful"` step draws one of `DUEL`, `CONSENT`,
  `PLACE` from its `Random` (`fight.lawfulAttackFor(by, on, 1.0D, WHY[random.nextInt(3)])`). Never
  `UNKNOWN`: a live fight never holds one, and a prune that drops one direction of a pair would flip
  it from duel to consent while the telling reads `BY_REASON`, a disagreement no real fight has.
  `UNKNOWN` is covered by the rule tests of task 3 and the audit test of task 5. Fence v's two guards at 153 and 179 read `!Openers.BY_REASON.opens(opening)` in place of
  `opening.wasLawful()`, so the telling fence covers consent and place openings. Add a `lawfulPetBiteFor`
  to `Fights` taking the reason, and draw it the same way at 578.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SelfDefenceFencesTest"`. Expected: PASS if
  task 3 holds every rule to one `Openers`; a FAIL names the fence and seed, and means a reader still
  asks `wasLawful()` where it should ask `opens`. Fix that reader, not the fence.
- [ ] Run it larger once by hand: `build/fence-iii.properties` with `fights=20000`, then delete the file.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Hold the fight rules together for consent and place hits`

## Task 5: The audit voids the consent points

**Files:** Modify `TEST/record/audit/CaseAuditTest.java`.

- [ ] Write the test: a case whose fight is `unknownHitFor(ALICE, BOB)`, `melee(BOB, ALICE)`,
  `kill(BOB, ALICE)` (the V9-era consent shape), with a `system:case-solved` point on BOB filed under
  the shipped rule. `CaseAudit.judge` voids it. A second case, `unknownHitFor` both ways first, keeps
  its point. Copy the setup of the nearest existing "voids a point the rule clears" test.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*CaseAuditTest"`. Expected: PASS, since task 3
  already changed the rule the audit runs; a FAIL means `CaseAudit` judges without `Openers`.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Find the wanted points filed against players who had consented`

Then, on this branch, run `CaseAuditDumpIT` against a restored production copy with every migration
applied (`platform/paper-plugin/build/audit-db.properties`, never production), and compare
`build/audit-report.tsv` with the hand-found list of consent points
(120) and the hand-found Thorns list (18 expected of 21). Report any point outside those lists to the
user before going on. Skip this step only if no restored copy is available, and say so.

---

## Task 6: Thorns is nobody's (branch `fairplay/2-thorns`)

**Files:**
- Modify `PLUGIN/investigation/fight/FightRecorder.java:269-283` (`recordHit`)
- Modify `CORE/investigation/fight/AttackRowMapper.java` (`fromEntity`)
- Modify `CORE/investigation/attribution/CaseAttribution.java:240-245` (Javadoc of `THORNS`)
- Modify `TEST/fixtures/Fights.java` (`thornsFor`)
- Test `TEST/investigation/attribution/CaseAttributionTest.java`, `TEST/investigation/fight/AttackRowMapperTest.java`
  (or the existing round-trip test of the mapper), and the recorder test that covers Thorns today
  (`grep -rln "thorns" platform/paper-plugin/src/test/java`)

- [ ] Write the failing tests:

```java
// CaseAttributionTest
@Test
@DisplayName("Thorns names nobody: the attacker who pricked themselves on it is not a murder")
void thornsAloneNamesNobody() {
    FightDto fight = Fights.fight()
            .consentHitFor(Players.ALICE, Players.BOB, 2.0D)
            .thornsFor(Players.BOB, Players.ALICE, 2.0D)
            .thornsFor(Players.BOB, Players.ALICE, 2.0D)
            .build();
    AttackDto last = List.copyOf(fight.attacks()).getLast();
    KillingBlows.stamp(fight, Players.ALICE, AttributionRule.DEFAULT, last.timestamp());

    Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.ALICE, AttributionRule.DEFAULT)).isEmpty();
}

@Test
@DisplayName("Thorns finishing somebody another player beat down names that player")
void thornsFinishingABeatingNamesTheBeater() {
    FightDto fight = Fights.fight()
            .meleeFor(Players.CARL, Players.ALICE, 16.0D)
            .melee(Players.ALICE, Players.BOB)
            .thornsFor(Players.BOB, Players.ALICE, 3.0D)
            .build();
    AttackDto last = List.copyOf(fight.attacks()).getLast();
    KillingBlows.stamp(fight, Players.ALICE, AttributionRule.DEFAULT, last.timestamp());

    Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.ALICE, AttributionRule.DEFAULT))
            .containsExactly(Players.CARL);
}
```

  `thornsFor` now answers with `answeredByNobody(victim, CRIME)`. Keep a second fixture,
  `storedThornsFor(wearer, victim, damage)`, with today's `answers(wearer, victim, CRIME)`, for the
  mapper test. Then:
  - `AttackRowMapperTest`: a row written from `storedThornsFor` reads back through `fromEntity` with
    `answeringAttacker()` empty and `answeringVictim()` the one pricked.
  - `HazardRecordingTest.thornsIsNoSwing` (line 302), renamed `thornsIsNobodys`: its last assertion
    becomes `Assertions.assertThat(attack.answeringAttacker()).isEmpty()`, its `@DisplayName`
    "Thorns is nobody's, and is no swing of what they hold". A second test: ALICE is knocked by CARL
    (the existing knock helper of this class), BOB's Thorns pricks her, she lands in lava, and the
    lava is still CARL's.
  - `KillCreditTest`: the reporter's fight (`consentHitFor(ALICE, BOB)`, two `thornsFor(BOB, ALICE)`,
    stamped) gives `KillCredit.read(...)` a credit with no killers and an empty `killer()`, so the
    kill limit counts nothing for BOB. `DeathInvestigationListener.killerOf` (line 392) reads the
    recorder's `LastHit`, whose answer is now empty, so the death asks `isCrimeWithNoKiller` and the
    case names nobody; the live test of task 10 holds that end to end.
  - The entity's kill credit: `DamageRecordListener:44-46` sets the killer only from what the
    recorder wrote against, so for Thorns it sets nothing and vanilla's credit (the wearer) stays on
    the entity. Nothing of ours reads it while the fight holds a killing blow (`killed()` at
    `DeathInvestigationListener:361` reads `KillCredit` first). Other plugins' kill statistics still
    count the wearer, as vanilla does; add that to the spec's Known limitations in this commit.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*CaseAttributionTest" --tests "*AttackRowMapperTest" --tests "*HazardRecordingTest" --tests "*KillCreditTest"`
  and expect FAIL: the wearer is named, the stored row keeps the wearer.
- [ ] Implement:
  - `recordHit`: `Optional<UUID> answering = thorns ? Optional.empty() : WhoAnswers.forDamage(source, damager);`
    and, for Thorns, no `movedBy` call (a comment: Thorns moves nobody the hazard rule should hear of;
    taken as a move by nobody, it wiped out the knock that really sent them).
  - `fromEntity`: when `CaseAttribution.isThorns(attack)` and the row names an answering attacker,
    `read.answeredByNobody(row.answeringVictimUuid(), lawfulness)`. Comment: rows written before
    this change named the wearer.
  - `CaseAttribution.THORNS` Javadoc: nobody answers; it leaves nothing to find.
- [ ] Run the same command and expect PASS. Then the attribution and fight packages, as in task 3.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Stop charging the wearer of Thorns armour`

---

## Task 7: The fight and duel bars (branch `fairplay/3-fight-bars`)

**Files:**
- Create `PLUGIN/investigation/fight/FightBars.java`
- Modify `PLUGIN/investigation/fight/CombatState.java` (a `fighting` query)
- Modify `PLUGIN/paper/HomelandSecurity.java` (build it after `duelManager`, a 20-tick timer beside
  `duelManager()::tick` at line 2149, hide every bar in `onDisable`)
- Modify `CORE/investigation/InvestigationLifecycleSettings.java` (`fight-bar`),
  `PLUGIN/duel/DuelSettings.java` (`duel-bar`)
- Modify `RES/game-config/investigation-lifecycle.yml`, `RES/game-config/duel-config.yml`,
  `RES/messages.yml`, `CORE/text/MessageKeys.java`
- Modify the spec's Architecture line on `DuelManager` (see the deviation at the top)
- Test `TEST/investigation/fight/FightBarsTest.java`, `TEST/investigation/fight/CombatStateTest.java`

**Interfaces:**

```java
// CombatState
/** Who this player is fighting, and when the fight last saw a blow; empty when not in combat. */
public static @NotNull Optional<Fighting> fighting(@NotNull FightManager fightManager, @NotNull Supplier<FightLimits> limits,
                                                   @NotNull Server server, @NotNull UUID playerId)
public record Fighting(@NotNull Set<UUID> opponents, long lastActivityAtEpochMs) {}

// FightBars: not a listener; ticked once a second on the main thread
public FightBars(@NotNull Server server, @NotNull Supplier<FightManager> fights, @NotNull Supplier<FightLimits> limits,
                 @NotNull Supplier<DuelManager> duels, @NotNull Supplier<InvestigationLifecycleSettings> lifecycle,
                 @NotNull Supplier<DuelSettings> duelSettings, @NotNull ActionBarAlert alerts, @NotNull LongSupplier clock)
public void tick()
public void hideAll()
```

`opponents` is whoever answers on the other side of each hit `isBetweenPeople` counts for them, after
their own last death, that is a player (`server.getPlayer(id) != null`); a pet's hit names its owner.

`tick()`, for each online player:
1. `duels.get().duelOf(id)` present and `duel-bar` on: a `BossBar` titled `duel.bar-line`
   (`<player>`, `<time>` = `DurationUtil.format(remainingMillis)`), red, progress
   `remainingMillis / durationMillis` clamped to [0, 1]. Remember `Shown.DUEL`.
2. else `CombatState.fighting(...)` present and `fight-bar` on: `fight.bar-line` (`<players>` = the
   opponents' names joined with `, `, `<time>` = seconds left of `inactivityWindowMillis` since
   `lastActivityAtEpochMs`), yellow, progress = time left / window. Remember `Shown.FIGHT`.
3. else hide their bar.
4. When what was shown last tick was `DUEL` and is not now: `alerts.flash(player, duel.over-line, duel.over-flash-line)`.
   When it was `FIGHT` and is now nothing: `fight.over-line` / `fight.over-flash-line`.
5. Players who went offline are forgotten (their `BossBar` hidden and dropped).

One `BossBar` per player, kept in a `Map<UUID, BossBar>` and updated in place (`name`, `progress`,
`color`), so the client sees no flicker. `Player.showBossBar` / `hideBossBar` (Adventure).

Messages (new keys; `MessageKeys` constants `FIGHT_BAR_LINE`, `FIGHT_OVER_LINE`, `FIGHT_OVER_FLASH_LINE`,
`DUEL_BAR_LINE`, `DUEL_OVER_LINE`, `DUEL_OVER_FLASH_LINE`), each with a comment above:

```yaml
  # The bar at the top of the screen while you are in a fight. <players> is who you are fighting,
  # <time> how long until the fight ends on its own if nobody lands another blow.
  bar-line: '<yellow><b>IN A FIGHT</b> <white>with <players> <gray>·</gray> <time>'
  # Flashed above the hotbar when your fight ends. The two lines alternate for a couple of seconds.
  over-line: '<green><b>FIGHT OVER</b>'
  over-flash-line: '<white><b>FIGHT OVER</b>'
```

```yaml
  # The bar at the top of the screen while you duel. <time> is what is left of it.
  bar-line: '<red><b>DUEL</b> <white>with <player> <gray>·</gray> <time> left <gray>·</gray> a kill is not a crime'
  # Flashed above the hotbar when your duel ends, however it ended.
  over-line: '<red><b>DUEL OVER</b> <white>A kill is a crime again'
  over-flash-line: '<yellow><b>DUEL OVER</b> <white>A kill is a crime again'
```

Config (each with a comment, both `true`):

```yaml
# Whether a player in a fight sees a bar at the top of the screen naming who they are fighting and
# counting down to when the fight ends on its own. Set false to show no bar.
fight-bar: true
```

```yaml
# Whether both duellists see a bar at the top of the screen counting down the duel. Set false to show no bar.
duel-bar: true
```

The interrupted duel already flashes `DUEL INTERRUPTED`; `FightBars` must not flash `DUEL OVER` over
it. `DuelManager` adds each player it flashes to a `Set<UUID>`, and `FightBars` takes the mark
(`public boolean takeFlashed(@NotNull UUID player)`, which removes it and says whether it was there)
when it would flash a duel's end. Consumed by `FightBars`, never cleared by `DuelManager.tick`, so the
order the two timers run in does not matter.

The clock: whether a fight is still open is `FightRouting.findOpenFightForParticipant`, which reads
`System.currentTimeMillis()` (line 282) against `FightDtoImp.lastActivityAtEpochMs`, itself set from
the system clock. `FightBars` takes a `LongSupplier clock` only for the time left it shows. Tests
drive it as `clock = () -> fight.lastActivityAtEpochMs() + window / 2` for the half-full bar, and end
a fight by `fightManager.removeFight(fight)`, which is what a death that takes it does, never by
waiting out the window.

- [ ] Write the failing tests. `FightBarsTest` with a mocked `Server` and two mocked `Player`s
  (`Mockito.mock(Player.class)` answering `getUniqueId`, `isOnline`), a real `DuelManager` built as
  `DuelManagerDeathTest` builds it, a `FightManagerImp` with a fight from `Fights`, and a fake clock:
  - a player in a fight is shown a bar whose name contains the other's name, and progress 1.0 at
    the moment of the hit, 0.5 halfway through the window;
  - a player duelling is shown the duel bar, not the fight bar;
  - the tick after the fight is removed from the manager, the bar is hidden and `alerts.flash` is
    called once with `fight.over-line`;
  - the tick after the duel ends by time, `duel.over-line` is flashed once;
  - an interrupted duel flashes only `DUEL INTERRUPTED`;
  - `fight-bar: false` shows nothing and flashes nothing.
  `CombatStateTest`: `fighting` names both sides of a brawl, a pet's owner for a pet's bite, and
  nobody from before the player's own death.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*FightBarsTest" --tests "*CombatStateTest"`
  and expect FAIL: neither exists.
- [ ] Implement as above. `FightBars` is built in `HomelandSecurity` with
  `new FightBars(getServer(), this::fightManager, fightLimits, this::duelManager, this::investigationLifecycleConfig, this::duelConfig, new FlashingActionBar(this), System::currentTimeMillis)`
  (use the accessor names the plugin class has; `grep -n "fightLimits\|investigationLifecycleConfig()" PLUGIN/paper/HomelandSecurity.java`).
  `investigationLifecycleConfig` is the `AtomicReference` field (line 633); pass
  `this.investigationLifecycleConfig::get` as `FightLimits.supplier` is fed elsewhere, and the
  existing `FightLimits` supplier the recorder gets (`grep -n "FightLimits.supplier" PLUGIN/paper/HomelandSecurity.java`
  returns where it is built). It is not a listener and needs no host (it opens no screen).
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`. `ShippedConfigTest`, `MessageKeysTest`, `ConfigDefaultsTest`,
  `ConventionTest.noClassHoldsAConfigByValue` and `SettingComponentNamesTest` must pass.
- [ ] Commit: `Show a bar while a fight or a duel lasts, and flash when it ends`

## Task 8: Told when a fight starts by consent

No code: task 3 made a consent or place opening tell the attacker and the victim. Here only the live
check (task 10) and a line in `TESTING.md`'s manual checklist: "Hit a player with consent on: you are
told you started a fight; they are told they may defend themselves; both see the fight bar."

- [ ] Add the checklist line.
- [ ] Commit with task 7's branch: `Say in the checklist that a consent fight is told`

---

## Task 9: Two lines after a death (branch `fairplay/4-after-death`)

**Files:**
- Modify `CORE/investigation/fight/FightDtoImp.java` (`exchangedWith`)
- Modify `PLUGIN/investigation/fight/FightRecorder.java:322` (`died` returns who they were fighting)
- Create `PLUGIN/investigation/fight/FightOverNotices.java`, `PLUGIN/investigation/fight/FightOverListener.java`
- Modify `PLUGIN/investigation/DeathInvestigationListener.java:126`
- Modify `PLUGIN/paper/HomelandSecurity.java` (build `FightOverNotices`, register the listener in the
  `registerListeners(...)` array that holds `DeathInvestigationListener`, line 2539)
- Modify `RES/messages.yml`, `CORE/text/MessageKeys.java`
- Test `TEST/investigation/fight/FightOverNoticesTest.java`, `TEST/investigation/fight/FirstExchangeTest.java`
  (the existing exchange tests of `FightDtoImp`)

**Interfaces:**

```java
// FightDtoImp: players this one has an exchange going with, by who answers on each side
public @NotNull Set<UUID> exchangedWith(@NotNull UUID player)

// FightRecorder: taken before the death forgets them
public @NotNull Set<UUID> died(@NotNull UUID player)

// FightOverNotices
public FightOverNotices(@NotNull Server server)
public void died(@NotNull UUID deceased, @NotNull Set<UUID> survivors)   // tells each online survivor now, keeps the names for the respawn
public void respawned(@NotNull Player player)                            // tells them and forgets
public void left(@NotNull UUID player)                                   // forgets on quit

// FightOverListener: PlayerRespawnEvent (MONITOR) -> respawned, PlayerQuitEvent -> left
```

Messages:

```yaml
  # Sent to each player who was fighting somebody when that somebody died. Their next blow on them,
  # once they are back, would open a new fight with them as the attacker.
  over-after-death-line: '<prefix> <yellow><white><player></white> died. Your fight with them is over.<white> If they come back, killing them before they attack you is a crime.'
  # Sent to a player when they respawn, naming who they were fighting when they died.
  over-on-respawn-line: '<prefix> <yellow>Your fight with <white><players></white> is over.<white> If you attack them again, you start a new one.'
```

`DeathInvestigationListener:126` becomes
`fightOverNotices.get().died(id, fightRecorder.get().died(id));`, for player victims only (a pet
has nobody to read to). `exchangedWith` reads `exchangedPairs` before `lifeEnded` forgets them, so
`FightRecorder.died` collects from every live fight first, then tells them.

- [ ] Write the failing tests. `FightOverNoticesTest` (mocked `Server` and `Player`s, `Messages`
  loaded the way `FightStartNotificationsTest` loads them): `died(BOB, {ALICE})` sends ALICE
  `fight.over-after-death-line` naming BOB; `respawned(BOB)` sends BOB `fight.over-on-respawn-line`
  naming ALICE, and a second `respawned` sends nothing; `left(BOB)` before the respawn sends nothing.
  `FightDtoImp`: `exchangedWith(ALICE)` holds BOB after a melee between them, and not a player she only
  hit inside a duel.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*FightOverNoticesTest" --tests "*FirstExchangeTest"`
  and expect FAIL: the classes and methods do not exist.
- [ ] Implement as above.
- [ ] Run the same command and expect PASS.
- [ ] Run `./gradlew build`. `ConventionTest` counts listeners: raise its floor from 60 to 61, and the
  count in `CLAUDE.md` with task 11.
- [ ] Commit: `Tell both sides a fight is over when one of them dies`

---

## Task 10: Live tests

Read `TESTING.md` "How the bots join a 26.3 server" (line 138) before touching `src/test/e2e/`.

Branch 1 must first change `lib/attacks.ts` (lines 13, 34, 53, 99): select `a.lawfulness`, keep
`lawful: boolean | null` as `row === 'NULL' ? null : row !== 'CRIME'` so the existing specs read as
before, and add `lawfulness: string | null`. `pvp-brawls.spec.ts:643` (`onWilling.every(h => h.lawful)`)
also asserts `h.lawfulness === 'CONSENT'`, and the duel checks at 483-576 `'DUEL'`.
`pvp-brawls.spec.ts:584` flips (task 3). Then run `lawful`, `pvp-brawls`, `pvp-brawls-rules`,
`pvp-hazards` and `relog`, and read every failure before changing an expectation: only 584 is
expected to change.

On each branch after its last task, add to the specs and run them:
`./gradlew plugwrightTest -PtestFiles=lawful` (and `-PtestFiles=pvp-brawls-rules`, `duels` where named).
Read every snapshot diff before accepting it.

- Branch 1, `tests/lawful.spec.ts`:

```ts
test('a player who consented and struck back is not charged', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const v = watch(victim.bot);
  await gather(server, [player.username, victim.username]);

  victim.chat('/hs consent on');
  await chatLine(v, /You have consented/);
  await hit(server, player.username, victim.username, 2);
  expect(await chatLine(v, /is attacking you/)).toContain('You may defend yourself');
  await hit(server, victim.username, player.username, 100);
  await settle();

  // The attacker had not consented, so their death opens a case, with the consenting player named
  // and judged as defending: the stored self-defence flag is set.
  await casesAboutUntil(player.username, 1);
  await dbUntil('the case judged as self-defence', selfDefenceOf(player.username), rows => rows[0]?.[0] === '1');
});
```

  `selfDefenceOf(name)` is a query on the murder case table's `isSelfDefence` for the case whose
  victim is that player. Write it beside `casesAbout` in `lib/world.ts`, reading `casesAbout`'s own
  query for the table and column names. Without the fix the flag is `0`.
- Branch 2: Thorns needs a real swing at a player in Thorns armour (`/item replace entity <victim> armor.chest with diamond_chestplate[enchantments={thorns:3}]`,
  then `criticalSwing` from `lib/combat-melee.ts`) until the attacker dies; no case opens.
- Branch 3: `watch` in `lib/world.ts` records boss bars as it records action bars: a
  `bot._client.on('boss_bar', ...)` listener beside the `action_bar` one at line 53, pushing the
  title of an add or title-update packet to a new `seen.bossBars` and a removal as `'(removed)'`.
  A bot hit by another sees a title containing `IN A FIGHT`, then `(removed)` and an action bar
  `FIGHT OVER` once a third player kills the other (an end that needs no waiting); a duel shows
  `DUEL` and then `DUEL OVER`. If the packet's field names differ on the forked client, the section
  of `TESTING.md` read above says where the protocol mapping lives.
- Branch 4: after a kill the survivor reads `died. Your fight with them is over`, and the dead bot,
  respawned with the helper at `lib/world.ts:232`, reads `Your fight with`.

## Task 11: Update CLAUDE.md (on each branch, for what it changed)

- Branch 1, **Attribution**: "Whether it was lawful" becomes "Why it was no crime (`lawfulness`, V13)",
  with the five values and NULL; a lawful hit is nobody's to answer for, and only a duel's hit opens no
  exchange (`Openers`, the one rule); old `UNKNOWN` rows read per pair. Every "A lawful hit ... starts
  no exchange" sentence says "a duel's hit". The **Database** section: V13 in the rollback paragraph
  ("It starts with V13's column, then V12's ..."). The **Auditing** section: the consent points.
- Branch 2, **Attribution**: "Thorns is its wearer's to answer for" becomes "Thorns is nobody's", and
  why (written nowhere would excuse whoever beat them down).
- Branch 3, a short **Fight and duel bars** paragraph under Attribution's duel paragraphs: the boss
  bar, the pull once a second, why not the action bar, the two switches.
- Branch 4: the listener count (60 to 61, 56 Bukkit to 57) and one sentence on the two death lines
  under "A death takes the fight as its case's record".

Each branch commits its part with its last task.

## Task 12: Stepping in (branch `fairplay/5-step-in`)

**Spec:** "Stepping in". **Files:** `SelfDefenceResolver`, new `StepInWindow`, `AttributionRule`
(`stepInGraceMs`, with a three-number constructor that has none), `AttributionRules`,
`InvestigationLifecycleSettings` (`step-in-grace-seconds`, clamped to the window), the shipped
`investigation-lifecycle.yml`, `FightStartNotifications`, `FightBars` (takes `PlayerLives`),
`MessageKeys` and `messages.yml` (six `fight.` lines). Tests: new `SteppingInTest`; `StepInTellingTest`,
`FightBarsTest`, `AttributionRulesTest`; the two `SelfDefenceResolverTest` cases of a step-in after the
death move past the grace.

- [ ] Fail first: a step-in nine seconds after the attacker killed the defended is cleared, and not
  with no grace; Bob killing Alice after she stepped in on him is not cleared, in both modes.
- [ ] `defendedFrom`, one search both modes and both directions use, gated on a notice naming the pair
  so `MayStepInCostTest` holds; `stillToDefend` for the grace.
- [ ] `defendedByOpening` for the lines; `stepInWindow` for the bar.
- [ ] `./gradlew build`; CLAUDE.md (the bar, rule step 5, the step-in paragraph); TESTING.md item 11.
- [ ] Commit.

## Task 13: The audit joins split cases (branch `fairplay/5-step-in`, after V14)

**Spec:** "The audit joins split cases".
**Files:** create `core/.../record/audit/SplitCases.java`; modify `CaseAudit.java`
(a `judge` overload taking the neighbours), `CaseAuditor.java` (index the snapshots by death and pass
each case its neighbours); test `record/audit/SplitCasesTest.java`.
**Interfaces:** `SplitCases.StoredCase(FightDto fight, UUID victim)`, `SplitCases.byDeath(Collection<StoredCase>)`,
`SplitCases.neighbours(StoredCase one, NavigableMap<Long, List<StoredCase>> byDeath, long windowMs)`,
`SplitCases.cleared(StoredCase one, UUID charged, AttributionRule rule, List<StoredCase> neighbours, NavigableMap<Long, List<StoredCase>> byDeath)`,
`CaseAudit.judge(..., BiPredicate<UUID, AttributionRule> secondLook)`.

- [ ] Write the failing tests, each with two lives-less fixture fights built with `Fights`:
  the step-in 8 s after the defended's death is cleared; at 10 s, in the death's own second, untold,
  or after the deceased struck the bystander first, it is not; a burn left behind that killed the
  opener is cleared; a blow 20 s after the respawn is not; a case with lives is never looked at again.
- [ ] Run `./gradlew :platform:paper-plugin:test --tests "*SplitCases*"` and expect FAIL: no class.
- [ ] Implement as the spec says; the auditor indexes deaths once (`TreeMap` by death time).
- [ ] Run it again and expect PASS; run `CaseAuditTest`, `CaseAuditorTest`.
- [ ] Run `CaseAuditDumpIT` on the local production copy before and after: the new rows are additions
  only, include 301D-BDBA, and sit inside the hand-found lists of late step-ins and split-fight points.
  Read every row outside them.
- [ ] Update CLAUDE.md's audit section; run `./gradlew build`; commit.

## Self-check

| Spec requirement | Task |
|---|---|
| `Lawfulness` enum, `AttackDto.lawfulness()`, `RecordedAttack` signatures | 1 |
| `CrimeScope.judge`, duel wins | 1 |
| `HazardBlame.Contact`, `LastingHarm.Applied`, `LastHit` carry the reason | 1 |
| `LawfulHits` returns a `Lawfulness` | 1 |
| V13, entity, mapper, rollback, snapshot, checksums | 2 |
| Consent and place open an exchange; duel does not | 3 |
| `UNKNOWN` inferred per pair | 3 |
| `Openers` read by `SelfDefenceResolver`, `PetFights`, `FightDtoImp` | 3 |
| Blame unchanged (`answerableFor` keeps `wasLawful`) | 3 (no change; existing tests) |
| Notifications for consent openings; place openings silent (user's decision) | 3, 8 |
| Fences cover consent and place | 4 |
| Audit voids consent points; dump checked against the lists | 5 |
| Thorns nobody's, old `THORNS` rows read as nobody's | 6 |
| Boss bars, fill, duel replaces fight, end flash, switches | 7 |
| Two death lines | 9 |
| Live tests | 10 |
| CLAUDE.md | 11 |
| The audit joins split cases | 13 |
| Known limitations (old one-sided duels, prod Thorns rows, 19 voids, near-miss, other bars) | no code; stay in the spec |
