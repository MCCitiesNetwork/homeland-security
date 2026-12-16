# Schema changes

## How to change a table

`CREATE TABLE IF NOT EXISTS` creates a table that is absent and does **nothing at all** to one that
is present. So editing a table in `src/main/resources/schema/tables.sql` reaches a fresh database
and never reaches production, silently — the reads just come back empty.

Every change to an existing table therefore needs these in the same commit:

1. The edit to `tables.sql`, and to the Maria mapper's SQL, the entity record and its `@ConstructorArgs`.
2. A migration: a `.sql` file in `src/main/resources/sql/migrations/` and a `MigrationStep` appended to
   `HomelandSecuritySchemaMigrator.STEPS`.
3. The same statement in `expected-schema.sql`, which `SchemaSnapshotTest` holds `tables.sql` to.

`MigrationsTest` checks the list is coherent; `SchemaSnapshotTest` makes the schema change visible in
review. Neither can tell you the migration is *correct* — that still needs reading.

### Writing a migration

Migrations run **before** the tables are created, so on a first boot the table a step refers to does
not exist yet. A bare `ALTER TABLE` would fail and stop the plugin starting.

Write each step so it is harmless run twice and harmless against a brand-new database. MySQL has no
`ALTER TABLE IF EXISTS ... CHANGE COLUMN IF EXISTS`, so the idiom is to count the relevant row in
`information_schema` and prepare either the real statement or `DO 0`. `V1__rename_attack_z_column.sql`
is the worked example.

Append only, and never renumber. The version recorded in `homelandsecurity_schema_version` on a production database
is what decides which steps still have to run; renumbering makes an applied step look pending, or a
pending one look applied.

**Never edit a step that has shipped, either.** The migrator skips every step at or below the
recorded version, so correcting a file in place changes what a fresh database gets and nothing
whatsoever for one that already passed it. `migration-checksums.txt` holds a hash per file and
`MigrationsTest` fails the build on an edit; a new file needs a new line there.

`MigrationsTest` also refuses a step naming a table that did not exist when the step runs: the
snake_case names of `tables-before-v10.sql` up to V9, and the names in `tables.sql` after V10, which
renamed every table. The old names did not all follow one convention — `murder-investigations` had a
hyphen — and a step aimed at a name nothing answers to runs cleanly, matches nothing, and has its version
recorded regardless.

## Resolved

### `attacks.attack_<_location` → `attack_z_location`

`AttacksTableDao.getZ()` was annotated `@Column(name = "attack_<_location")` — a typo for `z` — and
had been live long enough to be the real column name in production. It worked only because every
generated query quotes identifiers in backticks, which is why nobody noticed.

Found by the first run of `SchemaSnapshotTest`. Fixed in the DAO, with `V1__rename_attack_z_column.sql`
renaming the column wherever the old name is still present.

### `murder-investigations.is_selfe_defense` → `is_self_defence`

A typo twice over: a stray `e` in the middle, and the American spelling where every other name in
this codebase uses the British one. Same cause, same fix — `V2__rename_self_defence_column.sql`.

The table is `murder-investigations` with a HYPHEN — the name `@Table("murder-investigations")`
produces — not the underscore convention every other table uses. The first cut of V2 targeted the
underscore name and so matched nothing in production; it now targets the real name and also drops the
typo column when a hand-run `ADD COLUMN` left a database carrying both names at once.

Correcting V2 in place was not enough. Databases that had already run the broken version had
version 2 recorded, so the corrected file could never be read again on the machines that needed it;
`V4__fix_self_defence_column_again.sql` carries the same change under a version they have not seen.

On at least one database a hand-run `ADD COLUMN is_self_defence` had meanwhile left both names
present, and the typo column was `NOT NULL` without a default — so every insert of a murder case was
refused outright and no case could be saved. V4 copies the values across and drops the leftover.

Two shipped column typos in twenty-two tables is worth noting on its own. Neither could be corrected
before, because there was no way to change a column that already existed, so both simply stayed.

## Five columns made NOT NULL by V11

The shipped DDL used to let five columns be NULL, though the plugin never wrote a NULL to any of
them: `Investigation.investigationType`, and `InvestigationScannerLocation.xCoordinate`,
`yCoordinate`, `zCoordinate` and `worldUniqueIdentifier`. V11 makes them `NOT NULL`, and the shipped
DDL says so. Production held no NULL in any of them (checked on a copy, 2026-11-26).

V11 changes nothing it cannot change safely. It counts the NULLs in each column first, all five
before any alter, and a column with one stops the step with an error that names the column and the
count. Nothing is deleted or defaulted, no column is changed, and V11 is not recorded, so the next
boot tries it again once the rows are put right. The count is MariaDB's own refusal made certain:
the ALTER alone refuses only in strict mode.

The Java side follows the schema. `InvestigationScannerLocationEntity` reads `int` coordinates and a
`@NotNull UUID` world. A scanner whose world is not loaded is skipped when the scanners are read,
and warned of once with the world ids (`InvestigationScannerLocations.located`), which
`InvestigationScannerLocationsTest` holds.
`SchemaRequiredColumnsIT` holds each of the five: a NULL stops the step, the column is named,
nothing changes and 11 is not recorded; a database from before ends as a new one is; a second run
does nothing; a new database passes; an insert of a NULL is refused afterwards.

### If V11 refuses to run

See `docs/database/V11.md`: the queries that find the rows, and what to do with them.

## To check against production before release

### A UUID column holding text that is not a UUID

`UuidStringTypeHandler` parses each UUID column with `UUID.fromString` while MyBatis reads the result
set. One value it refuses (anything that is not five hyphen-separated groups of hex digits) throws
inside the select, so that module's whole select fails, the boot load rethrows it, and **no case
loads**. A NULL is fine; a bad text is not. The likeliest one is `Attack.world`, a `VARCHAR(64)`
read as a UUID, where an old version might have written a world's name.

The UUID-typed text columns the case load reads are: `Investigation.investigationUniqueIdentifier`;
`MurderInvestigation.investigationUniqueIdentifier`, `corpseClueInvestigationUuid`;
`Fight.investigationUuid`, `fightUniqueIdentifier`; `StepInNotice.investigationUuid`, `attackerUuid`,
`victimUuid`, `bystanderUuid`; `Attack.uniqueIdentifier`, `investigationUuid`, `victimUuid`, `world`,
`attackerUuid`, `answeringAttackerUuid`, `answeringVictimUuid`; `PlayerCorpseClue.investigationUuid`,
`clueUniqueIdentifier`, `worldUniqueIdentifier`, `ownerEntityUniqueIdentifier`;
`TameableCorpseClue.investigationUuid`, `clueUniqueIdentifier`, `worldUniqueIdentifier`,
`ownerEntityUniqueIdentifier`, `entityUuid`, `tameableOwnerUuid`; `ItemClue.investigationUuid`,
`clueUniqueIdentifier`, `worldUniqueIdentifier`, `ownerUuid`;
`InvestigationDetective.assignmentUniqueIdentifier`, `investigationUniqueIdentifier`,
`detectiveUniqueIdentifier`.

This counts, per column, the values that are not a UUID in its canonical form. That is a superset of
what `UUID.fromString` refuses (it also takes a few loose forms), so a zero everywhere is the answer
that matters. Run it against a copy migrated to V10:

```sql
SELECT 'Investigation.investigationUniqueIdentifier' AS col, COUNT(*) AS bad FROM `Investigation` WHERE `investigationUniqueIdentifier` IS NOT NULL AND LOWER(`investigationUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'MurderInvestigation.investigationUniqueIdentifier' AS col, COUNT(*) AS bad FROM `MurderInvestigation` WHERE `investigationUniqueIdentifier` IS NOT NULL AND LOWER(`investigationUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'MurderInvestigation.corpseClueInvestigationUuid' AS col, COUNT(*) AS bad FROM `MurderInvestigation` WHERE `corpseClueInvestigationUuid` IS NOT NULL AND LOWER(`corpseClueInvestigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Fight.investigationUuid' AS col, COUNT(*) AS bad FROM `Fight` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Fight.fightUniqueIdentifier' AS col, COUNT(*) AS bad FROM `Fight` WHERE `fightUniqueIdentifier` IS NOT NULL AND LOWER(`fightUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'StepInNotice.investigationUuid' AS col, COUNT(*) AS bad FROM `StepInNotice` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'StepInNotice.attackerUuid' AS col, COUNT(*) AS bad FROM `StepInNotice` WHERE `attackerUuid` IS NOT NULL AND LOWER(`attackerUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'StepInNotice.victimUuid' AS col, COUNT(*) AS bad FROM `StepInNotice` WHERE `victimUuid` IS NOT NULL AND LOWER(`victimUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'StepInNotice.bystanderUuid' AS col, COUNT(*) AS bad FROM `StepInNotice` WHERE `bystanderUuid` IS NOT NULL AND LOWER(`bystanderUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.uniqueIdentifier' AS col, COUNT(*) AS bad FROM `Attack` WHERE `uniqueIdentifier` IS NOT NULL AND LOWER(`uniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.investigationUuid' AS col, COUNT(*) AS bad FROM `Attack` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.victimUuid' AS col, COUNT(*) AS bad FROM `Attack` WHERE `victimUuid` IS NOT NULL AND LOWER(`victimUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.world' AS col, COUNT(*) AS bad FROM `Attack` WHERE `world` IS NOT NULL AND LOWER(`world`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.attackerUuid' AS col, COUNT(*) AS bad FROM `Attack` WHERE `attackerUuid` IS NOT NULL AND LOWER(`attackerUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.answeringAttackerUuid' AS col, COUNT(*) AS bad FROM `Attack` WHERE `answeringAttackerUuid` IS NOT NULL AND LOWER(`answeringAttackerUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'Attack.answeringVictimUuid' AS col, COUNT(*) AS bad FROM `Attack` WHERE `answeringVictimUuid` IS NOT NULL AND LOWER(`answeringVictimUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'PlayerCorpseClue.investigationUuid' AS col, COUNT(*) AS bad FROM `PlayerCorpseClue` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'PlayerCorpseClue.clueUniqueIdentifier' AS col, COUNT(*) AS bad FROM `PlayerCorpseClue` WHERE `clueUniqueIdentifier` IS NOT NULL AND LOWER(`clueUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'PlayerCorpseClue.worldUniqueIdentifier' AS col, COUNT(*) AS bad FROM `PlayerCorpseClue` WHERE `worldUniqueIdentifier` IS NOT NULL AND LOWER(`worldUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'PlayerCorpseClue.ownerEntityUniqueIdentifier' AS col, COUNT(*) AS bad FROM `PlayerCorpseClue` WHERE `ownerEntityUniqueIdentifier` IS NOT NULL AND LOWER(`ownerEntityUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.investigationUuid' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.clueUniqueIdentifier' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `clueUniqueIdentifier` IS NOT NULL AND LOWER(`clueUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.worldUniqueIdentifier' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `worldUniqueIdentifier` IS NOT NULL AND LOWER(`worldUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.ownerEntityUniqueIdentifier' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `ownerEntityUniqueIdentifier` IS NOT NULL AND LOWER(`ownerEntityUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.entityUuid' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `entityUuid` IS NOT NULL AND LOWER(`entityUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'TameableCorpseClue.tameableOwnerUuid' AS col, COUNT(*) AS bad FROM `TameableCorpseClue` WHERE `tameableOwnerUuid` IS NOT NULL AND LOWER(`tameableOwnerUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'ItemClue.investigationUuid' AS col, COUNT(*) AS bad FROM `ItemClue` WHERE `investigationUuid` IS NOT NULL AND LOWER(`investigationUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'ItemClue.clueUniqueIdentifier' AS col, COUNT(*) AS bad FROM `ItemClue` WHERE `clueUniqueIdentifier` IS NOT NULL AND LOWER(`clueUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'ItemClue.worldUniqueIdentifier' AS col, COUNT(*) AS bad FROM `ItemClue` WHERE `worldUniqueIdentifier` IS NOT NULL AND LOWER(`worldUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'ItemClue.ownerUuid' AS col, COUNT(*) AS bad FROM `ItemClue` WHERE `ownerUuid` IS NOT NULL AND LOWER(`ownerUuid`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'InvestigationDetective.assignmentUniqueIdentifier' AS col, COUNT(*) AS bad FROM `InvestigationDetective` WHERE `assignmentUniqueIdentifier` IS NOT NULL AND LOWER(`assignmentUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'InvestigationDetective.investigationUniqueIdentifier' AS col, COUNT(*) AS bad FROM `InvestigationDetective` WHERE `investigationUniqueIdentifier` IS NOT NULL AND LOWER(`investigationUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'
UNION ALL
SELECT 'InvestigationDetective.detectiveUniqueIdentifier' AS col, COUNT(*) AS bad FROM `InvestigationDetective` WHERE `detectiveUniqueIdentifier` IS NOT NULL AND LOWER(`detectiveUniqueIdentifier`) NOT REGEXP '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$';
```

Nothing is changed for this until the count is in. If it is not zero, the fix is to read those
columns as text in the entities and parse each row in its module, so a bad value costs its row or its
case.

## What the version-table carry-over cannot tell apart

The migrator takes a bare `schema_version` as its own only beside this plugin's old tables
(`investigations` and `murder-investigations`) and only when its highest version is below 10: no jar
of ours recorded more under that name. A foreign table at 10 or above is left as it is, with one
warning, and the migrator starts its own table and runs every step against the old tables, which each
step is written to survive. What remains: another plugin's table at version 9 or below, in a database
that also holds our old tables, is still taken, as every earlier jar took it.

## What the schema tests cover, and what they do not

`SchemaSnapshotTest` diffs the shipped DDL against a checked-in copy of itself, opening no database
at all. `SchemaMigrationIT` runs each migration against tables the test itself creates. Their tests
can only confirm a migration agrees with itself, which is exactly how V2 passed while doing nothing,
and how a database carrying both column names went unnoticed until saving failed on a live server.

`SchemaRenameIT` goes further for V10. It builds every table as it was at version 9, migrates, and
compares what `information_schema` reports, column for column, index for index and foreign key for
foreign key, with a database made from nothing. It does this from two starting points:
`tables-before-v10.sql`, the shipped DDL at version 9, and `tables-production-before-v10.sql`, the
tables of the production database dumped schema-only on 2026-11-26 (no rows). From the production
one the old `schema_version` is seeded with versions 1 to 9, and the test checks the new version
table holds 1 to 11 and the bare one is gone. It runs the rollback and the half-finished run from
both too. `MigrationsTest` pins both fixtures' checksums, so what V10 is proved against cannot drift.

Differences between the two starting points, found by loading both into MariaDB 10.11 and comparing
`information_schema` and `SHOW CREATE TABLE` for every table: none. The same 28 plugin tables
(`jail_inventory_orphaned` and the hyphenated `murder-investigations` included) have the same
columns, order, types, nullability, defaults, keys, index names, foreign keys, engine, row format,
charset and collation. The dump differs only in text: it writes `bigint(20)`, `int(11)`,
`tinyint(1)` and `DEFAULT NULL` where the shipped DDL writes `BIGINT`, `INT`, `BOOLEAN` and nothing;
it writes `NOT NULL` on the three primary key columns that the shipped DDL leaves bare
(`investigations.investigation_unique_identifier`, `investigation_scanner_locations.unique_identifier`
and `murder-investigations.investigation_unique_identifier`); and it lists three `KEY` lines
(`fk_*`) that back a foreign key, where the shipped DDL names only the constraint. MariaDB stores each
pair as the same thing: a primary key column is `NOT NULL` whatever is written, and a foreign key with
no index of its own is given one under the constraint's name. The dump also writes each `CONSTRAINT` after
the `KEY` lines in `attacks`, `fights`, `investigation_detectives` and `item_clues`, where the shipped DDL
writes it before them: `information_schema` does not record the order. The one extra table is `schema_version`, which the shipped
fixture has the test create. A migrated production database therefore equals a fresh install, and no further migration is needed to
reconcile the two. A dump of production taken later may differ: if it does, add it as a third fixture
and do not edit these.
