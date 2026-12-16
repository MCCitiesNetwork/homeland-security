# Playbook alignment, stage 6: database

## Goal

Bring the database code in line with the playbook's `database` skill, without changing a stored
value or what any query returns.

## What changed

- **The database tests run on MariaDB 10.11**, the version production runs, and fail when Docker is
  not running. They skipped before, so a green build without Docker said nothing about the
  migrations while looking as if it did.
- **The version table is `homelandsecurity_schema_version`.** A bare `schema_version` is read by
  any plugin sharing the database. A database that recorded its version under the old name has the
  table renamed before anything is read. Where both exist, nothing is touched.
- **Migrations live in `src/main/resources/sql/migrations/`.** No file's contents changed.
- **Tables are PascalCase, named for one row, and columns are camelCase.** `fights` is `Fight`,
  `fight_start_epoch_ms` is `fightStartEpochMs`, and `murder-investigations` is
  `MurderInvestigation`. V10 does it.
- **A row record is an `XEntity`**, and every select of one says which column fills which
  constructor argument, in `@ConstructorArgs`. Filling by name is switched off.
- **Each mapper is two interfaces.** `FightMapper` declares the methods, with their Javadoc and no
  SQL. `MariaFightMapper` extends it and carries the SQL. Callers name the neutral one;
  `HomelandDatabase` hands them the registered one.
- **Every parameter has `@Param`**, and an entity's values are `#{entity.component}`.
- **A statement is a text block**, one clause to a line.

## V10, the rename

Nothing but names changes. A table is renamed in place with `RENAME TABLE`. Its columns are renamed
in one `ALTER TABLE` of `RENAME COLUMN` clauses, which keeps each column's definition. No row is
read or written. No type, key, index name or foreign key name moves.

Each table is two guarded steps:

1. The table is renamed when the old name is there and the new one is not.
2. Its columns are renamed when the table still has the first of the old column names. An `ALTER`
   changes all its columns or none, so one column says which state the table is in.

So it is safe in the three states it can meet: a brand-new database, where no table exists yet;
the old names, which is production; and the new names in whole or in part, because DDL commits as
it goes and a run that stopped halfway must be finished by the next boot.

`jail_inventory_orphaned` is renamed too. No table creation makes it and no code reads it: V3 made
it to hold belongings it moved aside, and staff read it by hand.

Index and foreign key names keep their old spelling (`idx_attacks_investigation_uuid`). The
playbook asks for `idx_snake_case`, which they are. Renaming them to follow the tables would be
more `ALTER`s on production for nothing a query can see.

`RENAME COLUMN` needs MariaDB 10.5 or MySQL 8.0. Production is MariaDB 10.11.

### What holds it

- **`SchemaRenameIT`** builds the tables as they were at version 9, from
  `src/test/resources/schema/tables-before-v10.sql`, migrates, and compares every column, index
  part and foreign key in `information_schema` with a database made from nothing. It does the same
  for a run stopped halfway, checks that rows read back under the new names and that a foreign key
  still cascades, and runs the rollback.
- **`MigrationsTest`** knows which table names existed when a step runs: the old ones up to V9,
  both for V10, the new ones after.
- **`DatabaseMappersTest`** holds the mapper pairs: one Maria interface per mapper, SQL on every
  method of it and none on the neutral one, `@Param` on every parameter, every `#{...}` naming a
  parameter and a component that record has, and every entity select listing the record's
  components in order with their types. A placeholder nothing fills is otherwise found only when
  its statement runs.

### The rehearsal

Run on a copy of the local copy of production, in a throwaway container:

| Check | Result |
|---|---|
| Size | 28 tables, 382,868 rows, 312 MB |
| Time for V10 through the plugin's migrator | 0.5 seconds |
| A digest of every row of every table, before and after | identical, all 28 tables |
| Schema after, against a database made from `tables.sql` | identical, apart from `JailInventoryOrphaned`, which `tables.sql` does not make |
| The rollback script, then the same digest and schema | identical to before |
| The real server booted on it | version table carried over, V10 applied, 14,593 cases loaded, none failed |
| `/hs admin audit` on it | 14,593 cases judged, 132 to void whole, 58 points |
| The audit from the code before the rename against the code after | the same 195 lines; one line lists the same two players in the other order |

The copy was at version 8 with V9's columns already in it, so the boot applied V9 and V10.

### Going back

`docs/database/V10-rollback.sql` undoes V10 and puts the version table back as `schema_version`
at version 9. It is for returning to a jar from before V10, run by hand with the server stopped.
`SchemaRenameIT` runs it.

## Rules set aside, and why

- **Native `UUID` columns and `DATETIME` timestamps.** The 69 UUID columns stay `VARCHAR(36)` and
  the 28 time columns stay `BIGINT` epoch milliseconds. Changing them rewrites every row of every
  table, where the rename rewrites none. The times are compared and subtracted as numbers
  throughout the attribution rules, and a `DATETIME` holds no more than a millisecond `BIGINT`
  already does. This is a change of representation with a real chance of loss and no behaviour to
  gain. It can be its own migration later if the network wants the columns readable by eye.
- **`SqlSessionWrapper`.** `HomelandDatabase` already gives one session per unit of work, typed by
  mapper, with the executor and the delays the threading rules depend on. A second wrapper beside
  it would be two ways to open a session.
- **The MariaDB driver.** The plugin connects with the MySQL driver the server provides. Shading
  another driver adds a megabyte to reach the same database.
- **"Never `+` in SQL", for one fragment.** Ten selects join a column list to
  `LiveCases.IN_SCOPE`. That fragment is the project's rule that no mapper writes the void filter
  itself, and an annotation value can only share text by concatenating constants. Every other
  statement is one text block.
- **Sealed result types for business outcomes.** The stores return what they returned before. The
  commands stage set the same rule aside for the same reason: the handlers were moved, not
  redesigned.
- **Durations in whole seconds.** The stored durations are milliseconds (`sentenceLengthMs`,
  `remainingMs`). Converting them is a data change, like the timestamps.

## Known limitations

- **A jar from before V10 cannot read the database after it.** There is no way to make the rename
  readable from both sides. The rollback script is the way back.
- **Anything outside the plugin that reads these tables by name breaks**, such as a dashboard or a
  hand-kept query. None is known in this repository.
- **A server with `lower_case_table_names=1`** stores `Fight` as `fight`. The new names differ from
  the old by more than case, so the migration still works and the queries still match.
- **The rehearsal copy is not production.** It was taken earlier and is smaller by whatever has
  happened since. A production run should be preceded by a backup.
