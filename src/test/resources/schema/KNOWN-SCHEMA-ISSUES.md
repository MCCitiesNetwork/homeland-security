# Schema changes

## How to change a table

`CREATE TABLE IF NOT EXISTS` creates a table that is absent and does **nothing at all** to one that
is present. So editing a table in `src/main/resources/schema/tables.sql` reaches a fresh database
and never reaches production, silently — the reads just come back empty.

Every change to an existing table therefore needs these in the same commit:

1. The edit to `tables.sql`, and to the mapper SQL and row record that read the column.
2. A migration: a `.sql` file in `src/main/resources/migrations/` and a `MigrationStep` appended to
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

Append only, and never renumber. The version recorded in `schema_version` on a production database
is what decides which steps still have to run; renumbering makes an applied step look pending, or a
pending one look applied.

**Never edit a step that has shipped, either.** The migrator skips every step at or below the
recorded version, so correcting a file in place changes what a fresh database gets and nothing
whatsoever for one that already passed it. `migration-checksums.txt` holds a hash per file and
`MigrationsTest` fails the build on an edit; a new file needs a new line there.

`MigrationsTest` also refuses a step naming a table that `tables.sql` does not create. Table names
do not all follow the underscore convention — `murder-investigations` has a hyphen —
and a step aimed at a name nothing answers to runs cleanly, matches nothing, and has its version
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

## Not covered by anything

Nothing compares the schema in production with the schema the code describes. `SchemaSnapshotTest`
diffs the shipped DDL against a checked-in copy of itself, opening no database at all; `SchemaMigrationIT` runs the migrations against tables the tests themselves create, in
whatever state the author imagined. Migrations are the only bridge between the two, and their tests
can only confirm a migration agrees with itself — which is exactly how V2 passed while doing nothing,
and how a database carrying both column names went unnoticed until saving failed on a live server.

Closing this needs a fixture: production's real schema (`mysqldump --no-data`), migrated, then
asserted equal to the shipped DDL.
