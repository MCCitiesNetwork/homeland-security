# HomelandSecurity

Paper 26.3 plugin for DemocracyCraft: police work, investigations, jailing, and
crime-scene clue gameplay. Java only. It runs on production servers, and stored data from earlier
versions is supported: their databases hold cases stored by every version before this one. Three Gradle modules, `api`, `core` and `platform/paper-plugin`,
each with its sources under `src/main/java`; every test is under `platform/paper-plugin/src/test/java`.

## Build

Gradle 9.6.1 via the wrapper. The Java 25 toolchain is auto-provisioned into
`~/.gradle/jdks` — the machine's default JDK is 21, so always go through `./gradlew`.

- `./gradlew build` — compiles, runs the tests, produces the shaded jar
- `./gradlew compileJava` — fastest correctness check while iterating
- `./gradlew test` — the test suite; seconds, no server and no database
- `./gradlew runServer` — boots a real Paper 26.3 server against `run/`, downloading
  WorldEdit, WorldGuard, packetevents and WeaponMechanics first. The plugin seeds its own
  config files from the jar, so a fresh `run/` boots exactly as a fresh server does;
  `./gradlew stageGameConfig` overwrites `run/`'s copies with the repo's

- `./gradlew plugwrightTest` — the live-server tests: bots on a real Paper 26.3 server, about forty
  minutes, never part of `build`, and run by CI only when started by hand (`live-tests.yml`). `-PtestFiles=jail` runs one spec, and
  `-Pe2eLane=1` moves the server and its database to ports of their own so a second checkout can run
  beside this one. They hold every command's tab completions, what each command does and every screen
  against snapshots, and play out killings, cases, jailings and escapes with bots that walk, hit and
  press buttons. Needs Docker and Node. It also fails on an `ERROR` line in the server's log, on a
  stack frame of the plugin's own code under a line of any level, when the plugin did not enable, and
  when it never registered its api (its boot chain did not finish). `./gradlew cleanE2e` deletes the
  generated server folder.

`TESTING.md` covers what is automated, what the bots check, what needs a person, and the manual
checklist. Read its "How the bots join a server newer than they are" before touching
`platform/paper-plugin/src/test/e2e/`: each line there was a failed run.

`-Xlint:all` is scoped to `compileJava`. Don't introduce new warnings.

How the build is laid out, following the paper-plugin-playbook:

- **Every version is in `gradle/libs.versions.toml`.** No version literal goes in a build script.
  The one exception is the toolchain resolver plugin in `settings.gradle.kts`: a settings script is
  read before the catalog exists.
- **The plugin's version is in `gradle.properties`** and nowhere else.
- **Three modules, and dependencies run one way: `platform:paper-plugin` to `core` to `api`.**
  There is no root `build.gradle.kts` and no root `src/`.
  - `api/` is what another plugin compiles against, and the one module that is published
    (`com.minecraftcitiesnetwork:homelandsecurity-api`). The compiler refuses an api file that names
    anything outside the api, and `ConventionTest` says why. It fails too on a file of the `api`
    package outside the `api` module or another inside it.
  - `core/` is persistence and rules: the mappers and entities, `HomelandDatabase`, the migrator
    with `schema/tables.sql` and `sql/migrations/`, and the rules that decide blame, records and
    debts, with what those reach. It names nothing in the plugin module; the compiler holds that.
  - `platform/paper-plugin/` is the plugin: the `HomelandSecurity` class, commands, dialogs,
    listeners, tools, every config and message file, and **all the tests**, the live-server ones
    included. Tests run with that folder as the working directory. A test that reads source or
    class files reads every module's through `fixtures/Modules` (`mainJava()`, `mainResource(...)`,
    `mainClasses()`, which `fixtures/MainClasses` scans), so no guard stops covering `api` and `core`.
  The jar is still `HomelandSecurity-<version>.jar`, in `platform/paper-plugin/build/libs/`, and
  `runServer` still uses `run/` at the repository root. A feature's package is in `core` and in
  the plugin module at once: `investigation` has its rules in one and its screens in the other.
- **`buildSrc` holds three convention plugins.** `homelandsecurity-conventions` sets the toolchain,
  the compiler and its lint arguments, Error Prone with NullAway, the repositories, JUnit and
  Checkstyle, for every module. `homelandsecurity-shared-relocation` holds every `relocate`, and the
  `checkShadedJar` task that reads the jar against that one list.
  `homelandsecurity-publish` is applied by `api` alone: a sources and a javadoc jar, the POM with its MIT
  licence, and the deploy repository only when `deployUrl` is given. `:api:javadoc` lets a missing
  comment through and fails on a broken link or a malformed tag. `platform/paper-plugin/build.gradle.kts`
  keeps what is the plugin's own: its dependencies, `runServer`, the live-server tests and the
  Docker, locale and classpath settings on `test`.
- **javac checks every Javadoc reference**, in every module and the tests (`-Xdoclint:reference/private`
  in `homelandsecurity-conventions`): a `{@link}`, `@see` or `@throws` naming a type or member that is
  not there, or an `@param` naming no parameter, fails the compile. It costs about half a second of
  the plugin module's four-second compile. `:api:javadoc` reads the rest of the api's comments as well.
- **Checkstyle runs in `check`**, from `config/checkstyle/checkstyle.xml`. `./gradlew build` fails
  on a wildcard, static, unused or duplicate import (a repeated one, one from the same package, or one
  from `java.lang`), on an inline fully-qualified type name, on a line over 160 characters, on
  `printStackTrace(` and on `System.out.` or `System.err.`, in tests as in the plugin. The two
  `printStackTrace` and `System.out` rules match inside comments too. There is
  no auto-formatter; `.editorconfig` sets the charset, line endings and indentation, and stops the IDE
  writing a wildcard import.
- **NullAway runs on `compileJava`** of every module, through Error Prone with every other check off. It fails
  `./gradlew build` on a `null` handed to a `@NotNull` parameter, return or field, on a dereference
  of something `@Nullable`, and on a `@NotNull` field a constructor leaves unset. It reads Paper's
  own annotations too, so `event.getClickedBlock()` is nullable to it. It reads the
  `@ConfigSerializable` types like any other class: their components are `@NotNull`, since the loader
  never hands one a null (see Configuration). Tests are outside it.
- **CI is `.github/workflows/build.yml`**, with the live-server tests in `live-tests.yml`, started
  by hand only. `build.yml` runs `./gradlew build` on JDK 25 on Linux, and
  `./gradlew check -PskipDatabaseTests` on Windows, which is there for what differs by platform.
  `-PskipDatabaseTests` leaves out every `*IT` class, so a database test is always named that way,
  and every test tagged `load` (`ShotIntentLoadTest`, whose time budgets belong to the machine they
  were measured on).
  The playbook has no such switch: its database tests always run. Use it only where Docker cannot
  run a Linux container.
- **`.github/workflows/deploy.yml` publishes the api** when a GitHub release is published. The tag
  is the bare version (`2.0.0`) and must equal `gradle.properties`, or the run fails. A `-SNAPSHOT`
  version goes to `/snapshots`, anything else to `/releases`, on
  `maven.minecraftcitiesnetwork.com`. The address is written in the workflow, since the build
  already downloads from it. The account is two repository secrets, `MAVEN_USERNAME` and
  `MAVEN_PASSWORD`. A manual run must be started from a release tag, which is checked the same
  way; one started from a branch fails, since nothing names the version it would publish.
- **A release is cut in five steps**, as the playbook's release skill says:
  1. Set `version=X.Y.Z` in `gradle.properties`, with no `-SNAPSHOT`.
  2. Commit that, on `master`.
  3. Tag the commit `X.Y.Z`, the bare version.
  4. Publish the GitHub release for the tag. `deploy.yml` checks the tag equals the version,
     builds and tests, then publishes the api to `/releases`.
  5. Set the next version, `X.Y.(Z+1)-SNAPSHOT` or whatever comes next, and commit it.
- **A development build is `-SNAPSHOT`.** A release is a major version when upgrading needs an
  operator, as 2.0.0 did: V10 renames every table, and `/hs admin wanted add` takes its fine as a
  number before the reason.

## Playbook alignment

The plugin is being brought in line with the paper-plugin-playbook in eight stages. The list, and
what each covers, is in `docs/superpowers/specs/2026-11-23-playbook-alignment-build-design.md`.
Each stage has its own spec and plan beside it.

| # | Stage | State |
|---|---|---|
| 1 | Build and style | done |
| 2 | Wiring and class shape | done. Outside the dialogs and commands a class takes a `Plugin`, a `Logger` and a `Supplier` per thing it reads. A dialog, command, tool or scene class, and the few listeners and managers that open a screen or hand the plugin on, take their feature's host interface |
| 3 | Configuration | parts A to E done, and the "blank is `""`, with a method that says it is on" form applied to the records: operator files are never written; reload is all or nothing; defaults live in compact constructors; every component is required, and the loader is the one place a blank key becomes a value; a config type is held to the nullability rule like any other class; every config record, and every interface one implements, is named `XSettings`. Set aside: consumers take a `Supplier` of the config and not the `AtomicReference` itself, because a `Supplier` of the accessor keeps the "not initialized yet" failure that a bare `get()` would turn into a null |
| 4 | Localisation | done, except for what is set aside (see the localisation spec): `Messages` is still a static holder, which goes with the dialogs and commands; the `game-config/` templates keep `%name%` placeholders and `MiniMessageUtil`; `open-case-link-minimessage` still carries its own click; console lines are still components; and the plugin's own object names (`Describable`s) stay in Java |
| 5 | Commands | done: Brigadier, no command library in the jar. Set aside: `.command.` permission nodes (the nodes gate features, not commands) and sealed outcomes (the handlers were moved, not redesigned) |
| 6 | Database | done: PascalCase tables and camelCase columns (V10), `XEntity` records with `@ConstructorArgs`, a neutral and a Maria interface per mapper, V11 making five required columns `NOT NULL`. Set aside: native `UUID` and `DATETIME` columns (they rewrite every row), `SqlSessionWrapper`, sealed outcomes |
| 7 | Currency | done: an amount worked out from a rate is rounded once (`Money.payable`), Vault amounts are rounded at the boundary. Set aside: `double` for fines and debts, which stay whole cents |
| 8 | Packages, modules, release | done: `api`, `core` and `platform:paper-plugin`, the publish convention, `deploy.yml`, version 2.0.0-SNAPSHOT, the base package renamed to `com.minecraftcitiesnetwork.homelandsecurity`, and packages by feature, with `investigation`, `record` and `jail` split into sub-packages |

Until a stage is done, the section of this file for its area describes the code as it is, and the
code is what to follow.

## Tests

Plain JUnit 5 with AssertJ. `./gradlew build` runs it.

Three kinds, and the middle one is the unusual one:

- **Rule tests** cover the pure logic that decides things about players: who a case
  blames (`CaseAttributionTest`), whether a killing was self-defence,
  how someone died, whether a stored row survives the round trip. Every defect in
  the "bystanders" incident lived in code of exactly this shape, so this is where a
  change to blame, sentencing or attribution earns a test.
- **Wiring tests** (`wiring/`) check the things that fail *silently*, which is this
  codebase's characteristic failure mode:
  - `DialogWiringTest` — reads the bytecode of each `MenuDialog`, with its superclasses,
    lambdas and nested classes, and fails on any call to `ActionButton.Builder.build()` or
    `DialogAction.customClick`. A menu makes a button only through `MenuDialogs`, so a live
    button that does nothing cannot be built by accident. It also fails a menu that calls
    `ActionButton.Builder.width` or `DialogType.multiAction`, and one that is not a `NavigableMenu`,
    so no screen leaves the shared layout, and any class but `MenuDialogs` that calls `DialogResponseView.getText`, since a box
    is read with `typed` and a choice with `chosen`. And it fails any class but `MenuDialogs` that makes a
    dialog, since only `MenuDialogs` leaves out what a screen passes as left out. It fails, too, when
    its scan finds fewer than the 73 menus there are.
  - `ShippedConfigTest` — every registered file ships in the jar and reads into its
    type through the plugin's own path; every key a type reads is in the shipped file,
    every shipped key is read, and every shipped key has a comment above it, in every section
    and in every entry of a map of config types (a map the file ships empty, as `webhooks: {}`,
    has nothing to compare, and its example lives in its comment); every shipped file is registered. Modelled on Realty's `TaxesConfigTest`: the shipped file
    is now the whole default, so a key it lacks reaches no server at all.
  - `SchemaSnapshotTest` / `MigrationsTest` — the shipped DDL, `core/src/main/resources/schema/tables.sql`,
    against a checked-in snapshot statement for statement, every table a mapper names against
    the tables it creates; and the migration list against the files it names, the tables those
    files name, and a checksum per file, and of `tables-before-v10.sql` and `tables-production-before-v10.sql`, the two fixtures
    V10 is proved against. For V10 itself every `RENAME TABLE a TO b` must take a name from before to a name the
    shipped tables use, and the renames must cover every table from before. **Never edit a migration that has shipped.** The
    migrator skips every step at or below the version a database has recorded, so a
    correction reaches new servers and leaves production exactly as it was — which is how
    a broken V2 survived being fixed, and why there is a V4. Add a version instead. A step
    aimed at a name nothing answers to matches nothing and is recorded as applied: V2 named
    `murder_investigations` when the table was `murder-investigations`, and
    so matched nothing, while its own test built the wrong name too and passed. `CREATE TABLE IF NOT
    EXISTS` does nothing to an existing table, so changing a table in `tables.sql` needs a
    migration alongside it: a file in `core/src/main/resources/sql/migrations/` and a
    `MigrationStep` in `HomelandSecuritySchemaMigrator.STEPS`. Migrations run before
    the tables are created, so each one must be safe against a database where the
    table does not exist yet. See `platform/paper-plugin/src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md`.
  - `ConventionTest` — permissions declared match permissions checked, every listener
    is registered (each element of an array of listeners that reaches `registerListeners(...)` or
    `registerPacketListeners(...)` in the plugin class and its nested classes, and each `registerEvents`; a
    listener known only by an interface type, as a ternary leaves it, is named in the failure; and the two
    helpers are held to loop over their array and register each element), and every `Imp` implements an `api` interface (it fails, too, when its scan finds
    110 or fewer). `noImpInTheApi` fails on a class in the api module named `Imp`. `theApiStandsAlone` fails on an api file that imports anything of the
    plugin's outside the api, a static import included, and `theBlamePolicyStaysOutOfTheApi` on
    `AttributionRule`, `AttributionRules`, `CaseAttribution`, `SelfDefenceResolver`, `KillingBlows`,
    `KillCredit`, `HazardBlame`, `WhoAnswers` or `LastingHarm` in the api module (see Attribution
    for why). Two guards read the bytecode:
    `noSupplierOfAnImplementation` fails on a field or constructor parameter that is a `Supplier`
    of a concrete class implementing an `api` interface, and `noClassHoldsAConfigByValue` fails on a
    field holding a config (other than in a `Supplier`) and on a constructor that calls a method of
    a config type. A config is a settings type and every interface of the plugin's it implements, so a
    field typed as the interface counts. Its `CONFIG_HOLDERS` list names, with a reason each, the
    classes that hold one on purpose, and fails on a stale entry. `nothingTakesTheWholePlugin` and `noStaticPluginLookup` read
    the bytecode for the plugin class and its static lookup (see Wiring), and `noFieldHidesAnother`
    fails on a field named as a field of a class it extends.
  - `HostReachTest` — reads the bytecode of every main class and holds each to its own feature's host:
    what it takes, calls, reads a field of and casts to, which classes may name the plugin class or the api
    (`WHOLE_PLUGIN_ALLOWED`), and each crossing to another feature's host against its
    `CROSSINGS` list, both ways (see Wiring).
  - `SoftDependencyLoadingTest` — reads the bytecode of `initIntegrations`, with the lambda bodies and
    anonymous classes it makes, and fails if it names a class from a plugin that may be absent (its
    `OPTIONAL_PACKAGES` has a package for every soft dependency in `paper-plugin.yml`), or if there is no
    such method to read. A name counts wherever the bytecode holds it: an owner or a descriptor, an
    `invokedynamic`'s descriptor and bootstrap arguments, a class constant, an array type, a catch type.
    `registerPlaceholders()` is a separate method for exactly that reason; inlining it compiles cleanly,
    reads as a simplification, and breaks every server without PlaceholderAPI. It then reads every main
    class the same way, and each one that names an optional plugin must be on one of two lists. `GATED`
    is the classes built only behind that plugin's gate, each with the gate in a comment and the methods
    that build or call it, and nothing else may: `TreasuryPayoutServiceImp`, `NamebookNameSource`,
    `WeaponMechanicsShotListener` and the rest. `BRIDGED` is the classes every server builds, in which
    only one private static nested bridge may name the plugin, touched once the plugin is known to be
    enabled: `DirectionServiceImp`, `PermissionServiceImp` and `ProfileServiceImp`. Each of those is
    loaded through a class loader that cannot see any optional plugin, built, and has its public methods
    called. A lambda is linked, its types resolved, before the method it is handed to runs, so
    `optional.ifPresent(navigation -> ...)` over a Directions type threw `NoClassDefFoundError`, which
    `catch (Exception)` does not catch, on the first guidance on a server without Directions.
    A listener is where the server itself trips: it finds a listener's handlers by reading every
    method the class declares, private ones included, and one whose parameter or return type it
    cannot load costs the class all of them. The log says "has failed to register events for
    <class> because <type> does not exist", at every start. So a listener names an optional plugin
    only when it is on `GATED`, built only where that plugin is installed, or on `BRIDGED`, with the
    name inside its private static nested bridge: the server reads the listener's own methods'
    signatures, not their bodies and not a nested class.
  - `NestedLoopTest` — parses every module's main and test sources with the JDK's own compiler (`NestedLoopScanner`,
    held by `NestedLoopScannerTest`) and fails, naming file and line, on a loop inside another loop's body, in a lambda
    or local class too. It finds the source roots by walking for `*/src/*/java` and `*/*/src/*/java`, never into a `build`
    folder, `run` or `.git`, and fails, too, when it finds fewer than four roots or 850 files or fewer. It parses 300
    files to a compiler task, so the heap holds one batch of trees at a time.
  - `SignatureConventionTest` — reads the bytecode of every main class and fails on a
    reference-typed parameter, return type, record component or field with no `@NotNull` or
    `@Nullable` from `org.jetbrains.annotations`, on a `@Nullable` parameter, return type or record
    component outside a database type or a framework's signature, and on a class of static methods
    that is not `final` with a private constructor. Another library's `@NonNull` does not count. A
    `@ConfigSerializable` type is read like any other, for both rules. A primitive record component or
    field that carries `@NotNull`, `@Nullable` or `@Required` fails it too.
- **Database tests** (`database/`) run the migrations, the shipped DDL and the mappers' SQL
  against a real MariaDB 10.11, the version production runs, through Testcontainers and the
  production `HomelandDatabase` (`fixtures/TestDatabases`). H2 and SQLite both reject what this
  plugin emits (`ENGINE=InnoDB`, `utf8mb4`, backtick quoting), so nothing embedded can stand in.
  They **fail when Docker is not running**. They used to skip, and a green build without Docker
  then said nothing about the migrations while looking as if it did. `./gradlew build` therefore
  needs Docker. The one way to leave them out is `-PskipDatabaseTests`, which leaves out every `*IT`
  class and says so in the output; the Windows CI leg uses it. Nothing else skips them.

  If they fail to start when Docker *is* running, it is the API version: Engine 29 answers 400
  below 1.44 and the client negotiates older. The `test` task pins `api.version` and
  points at the socket; a Gradle test JVM inherits no shell environment. The container checks it
  is up through MariaDB's own driver, a test-only dependency; the plugin itself connects with the
  MySQL driver the server provides.

- **The boot loads by table, never by case.** Each load module makes one mapper call for its
  whole table, joined to the cases being loaded, and groups the rows by case in Java. Production
  had 12,942 murder cases when every module still asked for each case's rows separately: about
  116,000 queries per boot, each one its own scheduler thread. `BootLoadQueryCountIT` counts the
  queries and fails if a load goes back to one per case. A save writes each row in one statement
  (`INSERT ... ON DUPLICATE KEY UPDATE`), never a lookup first, and many rows as a batch.
  Once the cases are read, the other modules' queries run together; their rows are handed to the
  builders afterwards on one thread, in module order, so a builder never sees two writers.

- **A criminal record waits for the jail history.** Players join while the cases are still loading, before
  the jailing manager is built. A record is built with its owner's jail history and cached for the
  session, so `PlayerRecordManagerImp` takes a `CompletableFuture<JailingManager>` that completes once
  that history is in memory, and every read not answered by the cache composes on it. `bootFailed` fails
  it only when the jail was never built, so no read waits for ever; once the jail is built its history
  load always ends the wait, and a later stage's failure must not. Nothing the boot chain waits on before
  the jail is built may wait on a criminal record. `PlayerRecordManagerImpTest` and `FailedBootTest` hold it.

- **Tables are PascalCase and named for one row; columns are camelCase** (`Fight`,
  `fightStartEpochMs`). V10 renamed every one of them from snake_case, changing nothing but names;
  `SchemaRenameIT` holds a migrated database to the schema a new server gets, and
  `docs/database/V10-rollback.sql` is the way back, held by the same test, which runs the whole file
  twice: every step in it is guarded, the version table's too. It starts with V13, `lawful` put back
  from `lawfulness` (any reason but `CRIME` is 1), then V12's columns, dropped and
  the notices' key narrowed, then the `MODIFY ... NULL` of V11's five columns, since the migrated tables
  name them so, and its version delete is `>= 10`. It runs
  from two "before" pictures, each on its own: `tables-before-v10.sql`, the shipped DDL at version 9, and
  `tables-production-before-v10.sql`, a schema-only dump of production at version 9 taken 2026-11-26.
  The two agree table for table, so a migrated production database equals a fresh one. Index and foreign key
  names kept their old spelling (`idx_attacks_investigation_uuid`): renaming them buys nothing. A
  migration up to V9 names the old tables, and `MigrationsTest` knows which names existed when.
  `JailInventoryOrphaned` is in no table creation and no mapper: V3 made it, and staff read it by
  hand.

- **The version table is `homelandsecurity_schema_version`.** It was `schema_version`. The migrator
  renames a bare `schema_version` to it before reading, keeping its rows, but only when no
  `homelandsecurity_schema_version` exists and this plugin's own tables from before V10,
  `investigations` and `murder-investigations`, are both there: every install that booted a jar from
  before V10 has both, and no other plugin would name a table with that hyphen. Its highest version
  must also be below 10, since no jar of ours recorded more there; a higher one is another plugin's
  beside an install of ours older than the migrator, and is left with one warning while ours starts
  afresh and runs every step. Otherwise too the bare table is left exactly as it is.
  `SchemaMigrationIT` holds each case. A foreign table at 9 or below beside our old tables is still
  taken, as every earlier jar took it (`KNOWN-SCHEMA-ISSUES.md`).
  `HomelandSecuritySchemaMigrator.MIGRATIONS` and `RENAME_VERSION` are the one source of the folder
  and the rename's version for the migrator and the tests.

- **A row is an `XEntity` record, and every select says what fills it.** A select of an entity
  carries `@ConstructorArgs`: one `@Arg` per component, in the record's order, with the column and
  the `javaType`. Nothing is filled by guessing at names; that is switched off. A column named
  otherwise is selected `AS` the component's name, as `isSelfDefence AS selfDefence` is. A
  round-trip test with a distinct value in every column is what proves each one reads back.
  A select that may find no row returns `Optional<XEntity>`, never a null.

- **A NULL in a column costs only its own row or case, never the load.** A nullable column is read
  into a nullable component (`Integer`, not `int`): MyBatis hands a NULL to the constructor, and a
  primitive refuses it and fails the whole select. A column that is truly optional leaves its row or
  case incomplete, as `CorpseCluesModule` does for a corpse with no owner. A column the code treats as required is made
  `NOT NULL` by a migration, as V11 did for five, and read as a primitive or `@NotNull`; V11 refuses
  to run on a NULL and changes nothing (`docs/database/V11.md` has the query to find the rows, and the rollback script allows the five to be NULL again first).

- **A mapper is two interfaces.** `FightMapper` declares the methods, with the Javadoc and no SQL.
  `MariaFightMapper` extends it, overrides each method and carries the SQL, the `@Param` on every
  parameter and the column constants. Callers and tests name the neutral one
  (`database.query(FightMapper.class, ...)`, `session.getMapper(FightMapper.class)`);
  `HomelandDatabase` hands them the registered one. `DatabaseMappers.ALL` lists the Maria
  interfaces. An entity's values are written `#{entity.component}`. A statement is a text block,
  one clause to a line. The only things joined with `+` are the shared fragments: a column list
  (`COLUMNS`), `LiveCases.IN_SCOPE`, and `MariaWantedLevelHistoryMapper.SELECT_ENTRIES`, a whole
  select of an entry and its table, which four statements share and would otherwise copy.
  `DatabaseMappersTest` holds all of it. It finds the Maria interfaces by what they are, an interface
  with a method that carries a MyBatis annotation, and not by name. Each extends exactly one neutral one,
  and every neutral one (an interface named `XMapper` with no MyBatis annotation) is extended by exactly
  one registered Maria interface, since one that none extends has no SQL anywhere; a
  placeholder that names no parameter, a component the record does not have, an `@Arg` column the
  select does not return, or anything else joined into a statement (it reads the source, against its
  `SHARED_FRAGMENTS`), fails the build and not the first boot that runs it. MyBatis names a
  statement after the Maria interface, so a query count reads `MariaAttackMapper.insertIfAbsent`.

- **Writes are committed in the order they were asked for.** A save writes a whole row, so two
  saves of one record must not pass each other. `update`, `write`, `batch` and the transactions all
  run on one writer thread, one at a time; reads keep the pool of four. When each write took
  whichever thread was free, two charges filed together left a player's stored wanted level at 2
  under a history that said 3. A write must never wait on another write: it is the only one
  running. `close` lets the writes already asked for finish, for up to ten seconds.
  `DatabaseSessionsIT.writesKeepTheirOrder` holds it.

  One writer is a trade. It buys two things: writes commit in the order they were asked for, and
  two writes on one record can never cross. It costs two: one slow transaction delays every write
  behind it, and a shutdown can wait up to ten seconds. A queue per record was not chosen, because
  a transaction that touches several records or tables has no single key, so the order between
  queues is lost exactly where it matters. So the cost is watched instead: `SlowWrites` warns when a
  write ran longer than `RAN_TOO_LONG` or waited in the queue longer than `WAITED_TOO_LONG`, naming
  its mapper (or "a transaction"), the time and the queue, at most once a minute for each kind, the
  next line counting the ones in between. A write still running past `RAN_TOO_LONG` is warned of
  while it runs, and again each minute it goes on running, with the queue as it is then, so a write
  that never returns is seen. One timer on the database's own `after`, never a JVM timer, looks at
  the running write every `WATCH_EVERY` while any write is asked for, and is cancelled when none is.
  A write warned of while it ran says when it finished, on a limit of its own. `SlowWritesTest`
  holds it.

- **Pick the call by what the work needs** (`HomelandDatabase`). `query` reads in autocommit, so
  several reads are not one snapshot. `update`, `write` and `transaction` are one transaction,
  rolled back whole on failure; their statements return row counts, so a write that decides from
  its count - the property room handing belongings over only when its delete removed a row - uses
  `write`, never a read session. `batch` and `batchTransaction` are the same transaction with the
  writes sent together: use them for many rows, never for a count, since a batched statement
  returns none. A read inside one sends the queued writes first. DDL commits itself in MySQL and
  MariaDB, so `createTables` runs in autocommit. `DatabaseSessionsIT` holds each of these.

- **Writes run one at a time, and closing waits for them, for ten seconds.** A write still queued
  or running when that runs out is failed with the `CancellationException` "the database closed
  first", and one line says how many there were, so a save lost at shutdown is never silent. A
  shutdown flush that waits for its write waits through `HomelandDatabase.awaitOnShutdown`, which
  gives up after the same ten seconds.
  `close(lastWrites)` runs `lastWrites` once the database is quiet: every `after` wait failed, so no
  retry starts, and every write finished, with whatever its callbacks asked for in turn. The jail's
  sentences and the property room's unstored belongings are written there, by `onDisable`, so no row
  can arrive after their flush. Flushed before the close, a claim answered by a write still running
  could hold belongings back in memory after the flush had gone.
  A write asked for after the database has closed fails its future, as `after` does, and throws nothing at the caller.
  `HomelandDatabaseDelayedWriteTest` holds all of it.

Build fixtures out of the production classes (`fixtures/Fights`), not
hand-written stubs: `RecordedWeaponAttack`, `RecordedProjectileAttack` and the other `Recorded...`
attack classes. The attack types nest — `ProjectileAttackDto` is a
`WeaponAttackDto` is an `AttackerAttackDto` is an `EntityAttackDto` — and the rules
branch on `instanceof`, so a stub declared as a bare `AttackerAttackDto` is a shape
production never builds. The test would pass while exercising a branch the real code
cannot reach.

When a round-trip test needs values, give every field a **distinct** one, and keep
timestamps far from both zero and now. Two transposed constructor arguments once
made every stored time read back as 1970; a fixture full of zeroes and repeated
values hides exactly that.

## Layout

Each module's code is under `src/main/java/com/minecraftcitiesnetwork/homelandsecurity/`, the package
`com.minecraftcitiesnetwork.homelandsecurity`.

- **Before one player is told another is online, ask `presence.Visibility`, not the server.** A vanish
  plugin registers an `api.presence.PresenceFilter` with the server's services, and a player it hides
  is offline to every viewer who cannot see them: `find` and `findExact` answer empty. Where there is
  no viewer, as for Discord, ask `isHidden`. The filter is a service of its own and not a getter of
  `HomelandSecurityApi`, since players are announced during the boot, before that api is registered.
- `api/` (the `api` module) — interfaces and the value types they hand out, such as the record
  `TimestampDto` and the attack classes beside their interfaces. This is the contract other code
  depends on. Another plugin gets `HomelandSecurityApi` from the server's services
  (`Bukkit.getServicesManager().load(HomelandSecurityApi.class)`). `registerApi` registers it once
  the plugin has finished starting: on the main thread, at the end of `lateInit`'s chain, after
  asking every getter of the interface, and on no path where the boot failed. `onDisable`
  unregisters it first. `ApiRegistrationTest` reads the bytecode of every module and fails if anything
  else registers it, if `onEnable` calls `registerApi`, if anything `bootFailed` or `startDespiteErrors`
  reaches does, or if the step that does is handed to `exceptionally` and not `thenRun`, and fails on a
  method of the interface that takes an argument, since `registerApi` cannot ask one. With
  `mysql.enabled: false` the records are never built, so the api is never registered and the console
  says why. Registered in `onEnable`, it was there five
  ticks before the jailing manager, the investigations and the records, and their getters threw. It
  lists managers and services by their contracts and hands out no config object. A
  player's active sentence is a `SentenceSnapshot`, not the stored row.
- Everything else is **packaged by feature, not by layer**, in `core` and the plugin module
  alike. No package holds one kind of class for every feature, as `internal` and `listener` did: a
  feature's command, listener, screens, settings records, mapper, entity and rules share its package.

  | Package | What |
  |---|---|
  | `investigation` | the case itself, and what its sub-packages share: the case classes, the manager, the death that opens a case, the openers every case screen uses (`CaseScreens`, `InvestigationScreens`), the save modules' base |
  | `investigation.board` | the case board: its sections, lists and find, and `/hs investigation` |
  | `investigation.detail` | the case screen and what it opens: the evidence, the suspects, the attack log |
  | `investigation.admin` | Case Admin: the staff tools for one case |
  | `investigation.lifecycle` | who holds a case: claiming it, the drop for inactivity, the moves between a detective and the reports |
  | `investigation.attribution` | blame and self-defence: who a case names, the killing blow, the kill credit, whether a killing is a crime |
  | `investigation.hazard` | a hazard or lasting harm charged to whoever caused it |
  | `investigation.fight` | hits, the recorder and its listeners, `.firearms`, `.weapon` |
  | `investigation.clue` | clues and the search, `.corpse`, `.brushable`, `.driven` |
  | `investigation.step`, `.progress`, `.intent` | the steps screen and step bar, detective progress, missed shots |
  | `investigation.storage` | a case's own rows: the case, murder and detective tables, and the service that saves and loads a case |
  | `investigation.solved` | what a solved case sets off: the celebration, the pay, the victim told, the wanted points |
  | `investigation.search` | Admin Search, the staff search for cases by player |
  | `record` | criminal and police records, and what the sub-packages share: the record manager, the eraser, the record screens, My Status |
  | `record.wanted` | wanted points: filing them, their history and entry screens, tracking, and what a level does (stars, worlds, groups, alerts) |
  | `record.board` | the wanted board and its lists |
  | `record.file` | the player file and its staff actions |
  | `record.voiding` | voids and every screen that makes or reviews one |
  | `record.audit` | the audit of wanted points, and the audit list off a jail or wanted entry |
  | `jail` | jailing and sentences, and what the sub-packages share: `JailingManagerImp`, jail history, the jailing form |
  | `jail.bail`, `.surrender`, `.processing` | bail; turning yourself in; the processing room and its guide |
  | `jail.escape`, `.inventory`, `.mine` | escape, fugitives and recapture; the property room and the prison's own items; the mine |
  | `fine`, `economy` | fines, debts in cents and the debt screens; payouts, Vault and Treasury, every class that names Treasury's types |
  | `duel`, `killlimit`, `replay`, `minigame`, `emergency`, `scene`, `tool`, `region`, `guide`, `npc`, `role`, `marker`, `nexo` | one feature each |
  | `notification` | every notification service, and `.discord` for the webhooks |
  | `admin`, `home`, `settings` | the staff tools, the Home screen, a player's own settings |
  | `dialog` | the menu engine: `.menu`, `.nav`, `.list`, `.form`, and `DialogStyle` |
  | `command` | what commands share: `CommandRegistration`, the gates, arguments, help |
  | `config`, `database`, `text`, `profile`, `permission`, `integration`, `pathfinding`, `util` | what features share |

  The api has the same features under `api.` (`api.investigation.fight`, `api.jail`). It keeps the
  sub-packages it had and takes none of the split of `investigation`, `record` and `jail`: `api.jail`
  and `api.record` hold eight and thirteen contracts, and no sub-feature would hold more than two.
  A class is in `core` when it and everything it names can be built without the plugin module.
- `paper/` (`platform/paper-plugin`) — the plugin class, `HomelandSecurity`, alone among the main
  sources (`ConventionTest`). `paper-plugin.yml` names it as `main`, and the tests ask
  `fixtures/Modules` where it is.

An implementation of an `api` interface outside the api takes the `Imp` suffix
(`InvestigationManager` → `InvestigationManagerImp`). Nothing in the api is named `Imp`. A value the
api publishes is named for what it is:

- A plain value is a record with no interface beside it: `TimestampDto`, `LocationDto`,
  `JailHistoryDto`, `WantedLevelHistoryEntryDto`. Its factories and nested types are on the record.
- A value whose kinds the rules tell apart with `instanceof` keeps its interfaces, and its classes are
  named `Recorded...` beside them: `RecordedAttack`, `RecordedWeaponAttack`, `RecordedClue`,
  `RecordedPlayerCorpse`. `ItemClueDto` is the one such clue with no `Recorded...` class in the api:
  it has a single implementation, `ItemClueDtoImp` in `core`, which extends `RecordedOwnedClue`, so
  a second class beside the interface would have nothing to tell apart.
- A plain implementation of an interface other classes implement too is `Simple...`:
  `SimpleDescribable`, `SimpleKeyedDescribable`.

`ConventionTest.noImpInTheApi` holds it.

Add a class to its feature's package. Only touch the api when the contract genuinely changes,
since it is the surface other plugins compile against. The accessor names below are the one
exception: they were changed across `api/` at once, and that ships as the next major version.
A test sits in its subject's package. This work
took out of it everything that named code outside it: the `PacketBrushableAdapter.of(...)` factories and the other factories nobody called,
the plugin argument of `BrushableAdapter.apply` and `PacketBrushableAdapter.refresh`,
`InvestigationAccessHelper` (now in `investigation.progress`, taking a `Plugin` and four suppliers), and the
config getters of `HomelandSecurityApi`.

A listener is a `final` class named `XListener` that implements nothing else, and hands plain values
to a method on the service it was built with. `DamageRecordListener` is one of two exceptions: it hands
`FightRecorder` the live victim, damager and `DamageSource`, because the recorder reads health,
location, equipment and owner at the moment of the hit, which plain values would have to copy
wholesale. `ProjectileShotListener` is the other: it hands `ProjectileShots` the projectile it
launched, which the service keeps to ask each tick whether it is still flying, where it is and
whether somebody has deflected it. A service is never a listener itself: the fight
recorder is `FightRecorder`, which `DamageRecordListener` hands each damage event's values to, and
which the death and `HazardBlameListener` call. The vanilla projectiles in flight are
`ProjectileShots`, which `ProjectileShotListener` tells of each launch and landing and the recorder
and `ShotIntentTicker` read. `DeathInvestigationListener` still carries its logic itself, since its
one handler holds the whole death. There are 61: 57
Bukkit listeners, each implementing `Listener` and nothing else, and four packetevents listeners,
which extend `PacketListenerAbstract`. `AbstractMovementListener` is the one abstract base, for the two
packet listeners that watch movement. `ConventionTest` finds them by kind in the main classes, fails
when it finds fewer than 61, and holds the name, the `final`, the single interface and the
registration: each must be an element of an array that reaches the plugin class's `registerListeners(...)`
or `registerPacketListeners(...)`, followed through the bytecode from where the array is made to the
call, in the plugin class, its lambdas and its nested and anonymous classes. An array built and never
handed on registers nothing. `WeaponMechanicsShotListener` is the one registered elsewhere, by the class
that finds WeaponMechanics (`REGISTERED_ELSEWHERE`), which the plugin class must build.

**A crossing agrees with the server.** `RegionAsyncStatusListener` and `AsyncCrimeSceneListener` see a
player cross a police region's line or a crime scene's in their move packet, on the network thread.
The server applies the same move on the main thread: usually first, sometimes a tick later, and never
when it corrects the move. What acts on a crossing reads the server's position, so
`ServerAgreedTransitions` acts on each only once that position agrees, judged as the crossing was,
waiting a tick at a time: behind the crossings before it, then for up to five ticks of its own. Fired at once, the fugitive check sometimes found a
prisoner one step back inside the jail, started no countdown, and nothing asked again; and a body was
judged from one step above its scene, where the entry has no margin, and not shown. A crossing the
server never agrees with is dropped, and the tracker is set back to where the server has the player,
so their real crossing fires. A step out and back that the server never saw is no crossing. A player's
crossings are acted on in the order they were last seen: one seen again after the tracker was set back
goes behind any already waiting. A place's crossings alternate: one in the same
direction as the crossing of that place before it, still queued or already acted on, is not queued,
since setting the tracker back has the next packet see again what was already seen; a world change
forgets which way they last crossed, and a disconnect forgets the player. A crossing whose work throws is logged and dropped, and the
player's later crossings go on. It was noted as acted on first, so it is not tried again; an escape lost that way is still
marked by the fugitive sweep, which scans every online prisoner every twenty seconds
(`FUGITIVE_SWEEP_TICKS`). A
scene's crossings are kept by its case's id, never the scene, which would hold every torn-down scene
for the player's session. `RegionAsyncStatusListenerTest` and `AsyncCrimeSceneListenerTest` hold
each.

Every reference-typed parameter, return type, record component and field of main code carries
`@NotNull` or `@Nullable`, from `org.jetbrains.annotations` and no other annotation, private methods
and constructors included, and an enum's constructor with them, config types included. An array is
annotated as the array, `byte @NotNull []` and `TagResolver @NotNull ...`, never `@NotNull byte[]`,
which says it of the elements. A collection is annotated as the collection, and its elements only where they may be
null. A field is `@NotNull` when nothing ever leaves it null, and `@Nullable` when it starts null,
is cleared, or is compared with null. A class of static methods is `final` with a private
constructor.

A value that may be absent is never a null in a signature the plugin chooses. `@Nullable` on a
parameter, a return type or a record component is allowed in two places only:

- **A database type**: a row, a mapper's parameters, a type handler, and the few classes that turn a column's
  value into the plugin's, such as `DamageType.fromDb`. A nullable column is a fact about stored data.
  A mapper's return is not one: a select that may find no row returns `Optional<XEntity>`, which
  MyBatis fills from the row or leaves empty.
- **A signature a framework dictates**: a method that overrides one declared outside the plugin
  (Bukkit, Paper, MyBatis, the JDK), and a lambda's body.

Everywhere else, what may be absent takes one of these forms:

- A method that may have no answer returns `Optional<T>`, or `OptionalInt`, `OptionalLong` or
  `OptionalDouble` for a number. A future of one is `CompletableFuture<Optional<T>>`.
- A collection, array or string that meant "none" is the empty one, when empty and absent mean the
  same to every caller.
- A `Boolean` with three meanings is a small enum that names them.
- A parameter is `@NotNull`, and never an `Optional`. The caller decides before it calls. Where
  callers have two cases, write two overloads, or pass the null-object or empty value that exists.
- A record component that may be absent is an `Optional`, or the empty value of its type. The api's
  records are built so: `JailHistoryDto.reason()` is a component of type `Optional<String>`.
- A null a framework hands over (`event.getClickedBlock()`, `Bukkit.getPlayer(id)`, `Map.get`) is
  wrapped or checked where it is read, and never passed on.
- A service whose plugin is not installed is its null-object (`UnavailableXImp`), never null.
- A config type is under the rule too. Its components are never null, since each is
  `@Required @NotNull` and the loader reads a blank key as its empty value, and what a blank
  template switches off is an empty `Optional`, as a notification is.

A field is state, not a signature: it may be `@Nullable`, and it is never an `Optional`.
`SignatureConventionTest` reads the bytecode and fails on any of it; tests are outside it.

`SignatureConventionTest` checks the annotation is there; NullAway checks it is true. A report is a
null the code can hand over, so fix it first: the caller decides before it calls, or the value
becomes an `Optional`. If the code is right and NullAway cannot follow it, restructure so it can (a
local variable, `Map.Entry`, `getOrDefault`, `Objects.requireNonNull` with a message). Only then
`@SuppressWarnings("NullAway")` on the smallest element, with a one-line reason. An array of
inventory slots is written `ItemStack @NotNull []`, and a slot may hold null: the server's shape. The
element is not annotated, because a JetBrains `@Nullable` in front of the type also marks the array
itself as nullable. Read the server's arrays through `Contents`, and a `Player`'s position
through `Positions.of`, since the server declares both with a nullable answer.

An accessor has no `get`: `plugin.dialogStyle()`, `fight.attacks()`, `attack.answeringAttacker()`,
the way a record's reads. This holds for the plugin class and for `api/`. Three kinds keep their
names:

- a method an outside type declares (`getHandlers()`, `getHandlerList()`, `getLogger()`);
- a lookup that takes an argument (`getInvestigation(id)`);
- a boolean, which keeps `isX()`, `hasX()`, `wasX()` or `shouldX()`.

`findX()` on the plugin class returns an `Optional`.

A field of the plugin class that is null until later, and has an accessor that guards it, is named
`xOrNull`, so a bare name cannot skip the guard. Inside `HomelandSecurity`, call the accessor where
the value must be there. A field read directly is one the code handles null for, or needs the `Imp`
type of. A late-built field with no guarded accessor, reached only through a `findX()` `Optional`,
keeps its name.

## Wiring

`HomelandSecurity` is a very large `JavaPlugin` that most classes used to take whole and
reach through. New code takes what it actually uses:

```java
new AttacksModule(database)                            // needs only the database
new FugitiveStatusModule(homelandDatabase())
new InvestigationScannerLocations(this::homelandDatabase, getLogger())
```

Choose the form by what the dependency is:

| Dependency | Inject as | Why |
|---|---|---|
| A manager or service already built | the interface, never its `Imp` (`ConventionTest.noSupplierOfAnImplementation`) | the class becomes constructible with a fake |
| **Any config object** | `Supplier<XConfig>`, read where it is used (`ConventionTest.noClassHoldsAConfigByValue`) | `/hs reload` **swaps the instance** |
| Built later than its consumer | `Supplier<Dep>` | preserves today's lazy resolution |
| Scheduler, task ownership, registering a listener | keep `Plugin` | genuinely needs it |
| Logging | a `Logger` in the constructor, which the plugin class gives as `getLogger()` | the playbook's form; a class that holds a feature host logs through `plugin.plugin().getLogger()` and takes no second `Logger` |

The `Supplier` distinction is not stylistic. The plugin class holds each config in an
`AtomicReference`, and a reload sets it (`this.brushableAdapterConfig::set`), so a constructor
that takes a config *value* holds a stale one forever after the first reload — silently, and only
visible to whoever runs `/hs reload`. Same for anything built during `lateInit` and
consumed by something constructed in `onEnable`: resolving it eagerly throws
`IllegalStateException("... is not initialized yet.")` at construction. Every getter in the
plugin class for a late-built thing throws that until its field is set.

Outside the dialogs and the commands, a class takes a `Plugin` when it schedules or registers a
listener, a `Logger` when it logs, and a `Supplier` for each thing it used to read off the plugin:
`Supplier<JailingManager> jailingManager`, read with `jailingManager.get()` at the point of use,
exactly where `plugin.jailingManager()` was. The plugin class builds it with
`new BailServiceImp(this, getLogger(), this::jailingManager, this::bailConfig, ...)`, and a test
passes lambdas and `Loggers.quiet("<TestName>")`. Every dependency is a `Supplier` for now, a manager
built early included, because that keeps each read where it was and so cannot resolve anything sooner
than before. The class keeps the `Supplier` in its field and calls `get()` where it uses the value,
never in its constructor.

**Who takes a host, and who takes a `Plugin` and suppliers.** It goes by how the class is handed the
plugin:

- **A class a screen, a command, a tool or a scene hands the plugin to takes its feature's host.**
  Screens open each other, so handing each one a `Supplier` per thing it reads would mean twenty
  constructor arguments. That is every screen and confirmation, every command and its arguments,
  the tools, the scenes, and the helpers they call with their host: `MenuNavigator`, `CommandPlayers`,
  `CaseScreens`, `InvestigationScreens`, `CaseAdministration`, `CaseBoardContents`, `AdminSearches`,
  `AdminInvestigationSearch`, `AuditFilter`, `AuditRelations`, `VoidReview`, `WantedGroup`,
  `JailAdminSupport`, `CriminalRecordPlaceholders`, `WantedEntryPlaceholders` and `PluginReload`.
- **A class the plugin class builds takes a `Plugin`, a `Logger` and a `Supplier` per thing it reads**
  (above), unless it opens a screen or hands the plugin on to something that does. Those take their
  feature's host: the listeners `ProcessingRoomListener`, `CorpseInteractListener`,
  `BrushableChunkLoadListener` and `InvestigationScannerLocationListener`; `InvestigationManagerImp`,
  for its inactivity drop; `CrimeSceneManagerImp` and `ToolBootstrap`, which build the scenes and the
  tools; and the brushable adapters, which a scene builds.
- A class a screen or command builds that needs only a value or two takes those, as
  `CorpseTargetResolver` takes a `Supplier<InvestigationManager>` and a `Supplier` of its settings.

**What a host is.** Each feature has an interface that lists what its classes ask of the plugin:
`JailHost`, `RecordHost`, `InvestigationHost`, `DialogHost` and twelve more, each named for its feature
and in its feature's top package (`JailHost` is in `jail`, and `jail.bail` and `jail.processing` use it
too). The plugin class implements them all, so every call still reads the plugin as it is at that
moment, and a reload or a late start is seen as before.

What a host guarantees:

- A class that holds one cannot reach the plugin class: it can ask only for what the host lists, and
  a test can fake it.
- What a feature reads is written down, in one file. Add a method to the host when a class needs
  something new; it is one line.
- A class reaches no further than its own feature, which `HostReachTest` holds from the bytecode. A
  class takes, in a field, a parameter or a return, only its feature's host, the hosts that host
  extends, and `DialogHost` and `CommandHost`, which the menu engine and the command registration take
  from every feature. It calls methods only on those, and casts to no other. `CommandTreeHost` is the
  one host that is not a feature's, and only `HomelandSecurityCommands` takes it.

What a host does not guarantee:

- It does not say what one class reads: two classes of a feature share one list. Narrower would be a
  host per screen.
- It is not a wall. Every host is the same object, the plugin, so a cast would reach anything;
  `HostReachTest` refuses the cast, not the JVM.
- A feature that crosses to another can still hand that host on. The crossing is listed, but the
  other feature's class then reaches what its own host lists.
- A host gives its classes every method of the hosts it extends, so the list a class may call is its
  host's own methods and those of its parents. `HomeHost` extends `AdminHost`, which extends
  `ConfigHost`, so a Home class can call what admin and config list.

How hosts relate:

- **A host extends the hosts its feature only ever calls into.** `JailHost extends CommandHost,
  DialogHost`, so a jail screen passes itself straight to `MenuNavigator.show(plugin, ...)`.
  `HomelandSecurityCommands.registerAll` hands the plugin to every feature's commands, so it takes a
  `CommandTreeHost`, which extends them all and asks for nothing of its own.
- **Two features that open each other reach across by name.** The record and jail screens open one
  another, and interfaces cannot extend in a circle, so a record screen opens a jail screen with
  `plugin.jailHost()`. It returns the same plugin. A crossing only hands the other host on, to the
  other feature's class: nothing is called on it. Each one is in `HostReachTest.CROSSINGS`, as
  `jail -> RecordHost`, with its reason. A new one fails until it is listed, and one nothing makes any
  more fails too. A class that needs one value from another feature declares it on its own host
  instead, as the admin host declares `findFineDebts()`. So `plugin.recordHost().investigationHost()`
  in a jail screen compiles and fails the test, since the second call is on a host jail does not own;
  `investigationHost().adminHost()` no longer compiles, since nothing in the investigation feature
  opens an admin screen.
- **`plugin.plugin()`** is the `Plugin` itself, for the scheduler, a listener, a key or the logger:
  a class that holds a host logs through `plugin.plugin().getLogger()` and takes no second `Logger`.
- **A confirmation keeps its own host.** `ConfirmScreen` holds a `DialogHost`, `dialogHost`, which
  knows only what every confirmation needs. A subclass has a field of its own for its feature's,
  named for it (`jailHost`, `recordHost`). No field shares its name with a field of a class it extends
  (`ConventionTest.noFieldHidesAnother`): each confirmation once had a `plugin` of its own beside the
  base's, and two had three.
- **A command that only opens a screen** hands `ScreenCommand.register` the host that screen
  takes; the method reference decides which, and it is at least a `DialogHost`.

No host hands out `HomelandSecurityApi`: it reaches every published manager, so a host that gave it
would be a way round the host. `SceneBorder` takes a `Supplier` of the packet API, which a scene reads
off `SceneHost.packetEventsAPI()`. `HostReachTest` fails a class that names the api interface or the
plugin class (in a field, a signature, a call, a field read, a cast or a method reference) unless it is
in `WHOLE_PLUGIN_ALLOWED` with its reason; `DrivenItemDtoImp` is the one. It reads a host's `default`
methods like any class's code, and a read of another class's host-typed field counts as a reach.

`ConventionTest.nothingTakesTheWholePlugin` reads every main class's bytecode and fails on any class
but `DrivenItemDtoImp` that names the plugin class anywhere: a field, a signature, a call, a cast, a
constant, an annotation. An inline qualified name counts as an import does. It fails too on any other
class in the plugin class's package. A new test mocks the host (`Mockito.mock(JailHost.class)`), which
is small and says what the class may ask for. A test that must hand over the whole plugin uses
`fixtures/Plugins.mock()`, which answers `plugin()` and each `xHost()` with itself as the real plugin
does; a plain mock answers null.

Nothing looks the plugin up through a static. `HomelandSecurity.instance()` is called from one
place, `DrivenItemDtoImp`, a value type that resolves its own Nexo item. It is built by the config
loader inside every tool's and clue's settings, so nothing hands it anything; the configuration stage
rebuilds it. `ConventionTest.noStaticPluginLookup` reads the bytecode and fails on a second caller. A `NamespacedKey` of the plugin's is
`HomelandSecurityNamespacedKey.of(name)`, which needs no plugin and gives the key the server would.
How long a fight stays open and how far a hit may be from it are `FightLimits`: every
caller of `FightRouting` hands it a `Supplier<FightLimits>`, read at each routing decision, so the
router uses the server's settings whatever `FightManager` it is given.

A domain object that needs to announce something takes an `EventPublisher` rather than
calling `Event.callEvent()` inline — that one call was the only thing tying
`WantedLevelManager` and `JailHistoryManager` to a running server. It defaults to
Bukkit's own dispatch, so production is unchanged and a test passes a lambda.

## Threads

The Bukkit scheduler is for getting back to the main thread (`runTask`, and the main-thread timers),
never for work off it. An async Bukkit task holds a scheduler thread for as long as it runs or waits;
DemocracyLib sent every query that way, and one boot made over 10,000. Work off the main thread goes
on an executor of its own - `HomelandDatabase`'s for the database - and hops back with `runTask`.
`ConventionTest` refuses `run*Asynchronously` and `getAsyncScheduler`.

A delay before database work - a retry, a sweep - waits on `HomelandDatabase.after(Duration)`, never on
`CompletableFuture.delayedExecutor` or a scheduler of its own. `after` waits on the database's executor
and ends with it: a wait still running at `close()` fails, so nothing runs after the plugin has stopped.
`delayedExecutor` waits on a JVM-wide timer that nothing shuts down, and `ConventionTest` refuses it; a
delay before main-thread work is the scheduler's `runTaskLater`.

A time limit on a lookup is the same kind of wait. `orTimeout` and `completeOnTimeout` wait on that
JVM-wide timer too, and run what is chained on them on its one thread, so `ConventionTest` refuses
them as well. A limit is `Delays.within(future, limit)`, which `HomelandDatabase` implements over
`after`: a future of its own that fails with a `TimeoutException`, leaving the lookup itself running.
A lookup that answers in time ends its timer, which leaves the executor's queue then rather than at
the limit, so a page of names leaves no timers behind. A wait cut short by `close()` fails with the
`CancellationException` of the stop, never as a timeout, so nothing reports a lookup failure at
shutdown. `NameLookups` and `PlayerTargetResolver` wait this way, and so does the clue search's
reachability check, which says nothing when the stop cut it short.

## Commands

Paper's own Brigadier API, registered through `LifecycleEvents.COMMANDS` in `registerCommands()`.
`paper-plugin.yml` deliberately declares **no** `commands:` block. There is no command library in
the jar: no command takes a flag, which is the one thing Brigadier cannot do.

Each command family is a `public final class XCommand` with a private constructor and
`public static void register(CommandRegistration commands, HomelandSecurity plugin)`. Handlers are
static methods that return `Command.SINGLE_SUCCESS`. Add a command by writing the class and adding
its `register` call to `HomelandSecurityCommands.registerAll`, the one list of every command, which
`registerCommands()` calls and a test calls too. What the classes share:

- **`CommandRegistration`** is where a class puts its branch. Almost everything is under one root,
  `/homelandsecurity` with its alias `/hs`: add with `commands.hs().then(Commands.literal(...))`.
  Brigadier merges branches that start with the same word, so a class adds only its own. Every
  admin command goes under one shared builder, `commands.admin().then(...)`, never a
  `literal("admin")` of its own; `build()` refuses one. A command with a name of its own, such as
  `/cases`, is `commands.root("cases", description)`: the description is what the server's own
  `/help` shows for it, which says what the bare command does; without one Paper shows it blank.
- **A help line goes beside the branch**: `commands.help(usage, description, permissions...)`,
  `helpAllOf` when the command needs every one of them. Brigadier keeps no description, so
  `/hs help` prints these lines, sorted by usage, to whoever the permissions let through. A
  command only a player can use (its handler tells anybody else so) is marked
  `commands.help(...).playersOnly()`, and the console, which holds every permission, is not shown
  it. An argument is written `<name>` and an optional one `[name]`; a case is always `<case>`.
- **Help and the tree are held to each other** by `CommandHelpAgreesWithTreeTest`, which builds
  the real registration: every line's usage must name a command the tree runs, every command the
  tree runs must have a line unless it is on the test's commented `NOT_IN_HELP` list (the old
  spellings `track off`, `processing gps off` and `emergency open`), a line is shown to exactly the
  players the tree lets run it, and a root of its own runs what its `/hs` word runs for the same
  players. A command added without a help line fails it.
- **A requirement goes on the first word that belongs to one command only**, as
  `.requires(CommandGates.anyOf(...))` or `CommandGates.allOf(...)`. Never on a shared word such
  as `admin`: Brigadier's merge keeps the requirement of the branch added first and drops a later
  one without a word, so `CommandRegistration` throws when two branches give one word, at any
  depth, requirements that are not the same predicate instance. Predicates cannot be compared for
  what they let through, so two classes that put the same gate on one shared word share one gate
  constant. `build()` runs once; a second call throws. `CommandTrees.hideUnusable` then hides a shared word from a
  sender who may run nothing under it; without that pass `/hs admin` is offered to every player.
  A requirement runs every time the server sends a player their command list, so it is a
  permission check and nothing dearer.
- **An optional argument is two branches** that run one handler: the word executes, and the
  argument under it executes. The handler asks `CommandArguments.optionalString` or `has`.
- **An old spelling is a second word** with the same handler (`track cancel` and `track off`).
  Tab completion offers both.
- **An argument that depends on who is asking is a string resolved in the handler**, since
  Brigadier parses without the sender: `InvestigationArgument` (`any`, `onBoard`, `own`,
  `replayable`) and `ConfigNameArgument` in `command`. Each builds its node with
  `node(name)` and resolves with `resolveOrTell(context, name)`, which tells the sender when the
  word names nothing. One of an enum's constants is `CommandArguments.enumNode` and `enumOrTell`;
  a length of time is `durationOrTell`. A refusal there is a line in `messages.yml`, never a
  sentence written in Java.
- **Suggestions are asked for before the plugin is ready**: the server asks as soon as the commands
  are registered, before the configs and managers have loaded. A suggestion provider that reads
  something built late checks it first and offers nothing until it is there, through the plugin's
  `is...Ready()` or `find...()` where one exists and by catching the not-ready
  `IllegalStateException` where it reads the thing otherwise. `CommandSuggestions.of` catches
  nothing, so a real failure is not hidden. An argument node does no lookup when it parses: the
  case or config is resolved in the handler.

The live-server snapshots (`./gradlew plugwrightTest`) hold what every command completes to, what
it does and what help lists. Run them after touching a command, and read the diff before updating
a snapshot.

A command that takes no argument and only opens a screen for the player who typed it is
`ScreenCommand.register(commands, plugin, literal, permission, description, playersOnlyKey, Menu::open)`,
one call in `HomelandSecurityCommands.registerAll`: `/hs me`, `/hs settings`, `/hs debts` and `/hs voided`
are. A command any one of several nodes opens is `ScreenCommand.registerForAny` with the list, as `/hs calls` does with `EmergencyCallsMenu.PERMISSIONS`. The permission is left out of the call when anyone may use the command. Write a class of its
own only for a command that takes an argument or does something else.

`CommandPlayers` holds what player commands share: online-name suggestions (optionally gated on the
sender or narrowed to prisoners), the players-only sender check, and finding an online player by
name. Nine commands each carried their
own copy of the suggestion before it existed; use it rather than writing a tenth.

A command that takes any player, online, offline or never seen here, resolves the name with
`CommandPlayers.withTarget(plugin, sender, typed, action)`. It runs `action` on the main thread with
the target, tells the sender `common.player-not-found-result` for a name no account owns, and says nothing to
a player who has gone offline. `PlayerTargetResolver.resolve` asks through `AccountLookups`
(`plugin.accountLookups()`), the profile service's internal side, which fails where the published
`ProfileService` answers empty: it fails its future when the account lookup could not be made, such as
when the name service is unreachable, or has not answered within `LOOKUP_TIMEOUT` (15 seconds), and
keeps an empty `Optional` for nobody by that name, so the two read differently. A lookup that could not be made is
never remembered as a miss. A failed lookup says `wanted.resolve-failed-result`; the overload with a
message key after `typed` names another line, as `/hs record`, `/hs bail`, `/hs sentence` and
`/hs admin wanted` pass `common.player-lookup-failed-result`. Its `<error>` is `Failures.messageOf`. No command
writes its own resolve and hop, the admin commands included. A command whose target can only be an
online player, as `/hs admin minigame` is, uses `CommandPlayers.onlineOrTell` and looks nothing up.

Who may open the case board is one rule, `CaseBoardMenu.PERMISSIONS`: `detective` or
`investigation.list`. It is the board's `permitted`, Home's Case Board button, and the requirement
of `/hs investigation` (every form), `/hs emergency menu` and `/cases`
(`InvestigationCommand.caseBoardPermission()`). The board's section and find-result screens ask it too.
A command whose gate is any one of several nodes takes `CommandGates.anyOf(...)` of the list, and a
screen or Home button streams the same list with `HomelandSecurityPermission.has`. They agree because
they read one list. A screen with siblings under it states its node once, for the siblings, Home and
the command: `WantedBoardMenu.PERMISSION`, `ReplaySettingsMenu.PERMISSION` (the replay screens and
`/hs replay`), `AdminSearchMenu.PERMISSION`, `EmergencyCallsMenu.PERMISSIONS` (`detective` or `emergency.view`, the
list, `/hs calls`, `/hs emergency list`, `/hs emergency view` and Home; only a detective's rows open a claim),
`OutstandingDebtsMenu.PERMISSION` (`debt.others`, every screen of somebody else's debts and
`/hs debts`), `MyDebtsMenu.PERMISSION` (`debt`, My Debts, Pay All, `/debt` and `/debt pay`),
`PlayerFileMenu.PERMISSION` (`record.criminal.other`, `/hs player`), `DuelChallengeMenu.PERMISSION`
(`duel`, both duel screens, `/duel`, Home and My Status), `SurrenderConfirmMenu.PERMISSION`
(`jail.surrender`, `/surrender`, My Status and the processing room) and `VoidedListMenu.PERMISSION`
(`void.review`, the Voided list and every void screen, `/hs voided`, Home and Admin Search's Voided).
A button that opens one of these screens reads its constant, never the node. A command with one node
writes `.requires(CommandGates.anyOf(X))`, never a string literal. The player file's screens ask
`PlayerFileMenu.mayOpen`: the file, its Cases button and list, and Look Up.

`/hs investigation <case>` and `/hs investigation open <case>` open a case by the case board's rule
and nothing else. `CaseBoardContents.sectionFor(player, case)` is the section the board would put it
in, and `CaseBoardRows.opens(player, section)` is whether its row opens anything. Both commands go
through `CaseScreens.openFromBoardOr(player, plugin, case, Placement.ROOT, otherwise)`, which opens it
as that row would - to claim, to change, or read-only - and runs `otherwise` where the board would open
nothing. An unclaimed case asks a detective whether to claim it, opens read-only for anybody else who
passes the board's gate (`CaseBoardRows.Viewer.reader`), and opens nothing for anybody outside it
(`CaseBoardRows.mayOpen`). So a viewer with only `investigation.list` never sees a claim screen they
could not use. A case the board would not open is refused in chat (`emergency-claim.case-taken-result` for
another detective's open case, `investigation.not-on-board-result` otherwise). Their argument is
`InvestigationArgument.onBoard`, which reads every case, so the refusal can say why, but
suggests only the cases `CaseBoardContents.opensFor` the player.

A row or button on a staff screen opens its case through `CaseScreens.openById(player, plugin, caseId,
playerName, mayRead)`, never with the object it captured. It looks the case up again and opens it by
the same rule, except that an unclaimed case opens read-only for anybody `mayRead` lets in
(`Viewer.readingToo`), since a staff screen was their way in. A case that has left play shows the
screen again under the style's `case-gone-status` (`CaseScreens.refreshGone`). Where the board would open nothing, it opens what the record of
`playerName` says about the case (`RecordInvestigationEntryMenu`), since a staff screen was their way
in. That summary is gated by `mayRead`, the staff screen's own gate (`this::permitted`, or
`AuditEntryMenu.mayAudit` from the audit's rows), as a record's case list hands it the record's rule:
its ways in need different nodes, and no one node would keep them all. The admin search results, the
audit list, the player file's case list and a summary's Open Investigation open cases this way. Open
Investigation shows only where `CaseBoardContents.opensFor` the viewer. The board's own lists and find
results use the overload that takes the section they read, and show their own gone line instead.

A command that opens a screen leaves the screen's `permitted` to the navigator. When the command's
own permission lets in somebody the screen would not, it says why in chat before opening anything
(see Dialog menus, The permission gate).

## Text

Nothing formats a player-visible value at the call site.

- **`Messages`** — keyed lines from `messages.yml`, with the shared `<prefix>`. Bind
  runtime values with `Messages.value(...)`. Every key is a constant in `MessageKeys`.
  `MessageKeysTest` fails on a constant with no line, a line with no constant and a constant no
  code reads, and it holds each fallback for a `game-config/` template to that template's
  prefix: a fallback has `<prefix>` exactly when its template does, and one that has it is never
  read with `Messages.withoutPrefix`, which would drop it. A fallback or a line is never edited in place
  once shipped: a changed line takes a new key. A key the container lacks, or a line it cannot
  parse, renders as its own name and nothing throws, but a key an operator's `messages.yml` lacks
  is filled from the shipped file by the loader, so that happens only when the file will not load.
  The header of `messages.yml` says what each colour means.
  A key new in a release is named for what its text is, never its format (no `-minimessage`,
  `-text`, `-status` or `-body`): `-line` for a whole line in a body or in chat, `-entry` for one
  item's part of a line or list, `-result` for the line an action lands with, done or refused,
  `-note` for a part put into a line once, `-label` for a label. A key already shipped keeps its
  name. Where a changed line needs a new key and its `-line` name is the shipped one, take a more
  specific noun (`effect-points-line` became `effect-level-line`), never a suffix that means
  something else. A setting's component is named as its key is (`filed-result` into `filedResult`), and
  `SettingComponentNamesTest` holds the pair, with a commented list of the ones already apart.
  A count is followed by the s of its plural: `<count> clue<count_s>` through `Messages.value`,
  `%count% clue%count_s%` in a template (`MiniMessageUtil.pluralOf`: nothing after exactly 1, an s
  otherwise). `ShippedPluralsTest` fails a shipped line that writes a plural word after a count
  without it. A Discord template is not MiniMessage and has no plural: word it without one.
  The sentences written for a blank config line, a command's reply and `/hs admin config` are in
  `messages.yml`. Still in Java, on purpose or not yet moved: the names and descriptions of the
  plugin's own objects (`Describable`s such as `Corpse` and the replay components), the
  help lines each command class gives `/hs help`, a few fallbacks for a blank or unloaded config value
  (the jailing reasons, `DisplayValues`' Yes and No, `PlayerNames`' unknown name, "the officer"),
  the punctuation `/hs admin config` puts round a key and its type, and console lines. What
  clicking a link in a `messages.yml` line runs is attached in Java (`ClickEvent.runCommand`)
  and never written in the file. One config template still carries its own click:
  `open-case-link-minimessage` in `detective-notifications-config.yml`.
- **`MiniMessageUtil`** — renders a `game-config/` template. Placeholder map keys carry
  their percent signs (`"%name%"`, not `"name"`), and each value is bound as an
  *unparsed* tag, so player-authored text can never become markup. A stored
  `<click:run_command:'/op evil'>` would otherwise run as whoever clicked it.
- **`PlayerNames`**, **`DisplayValues`**, **`CaseReference`**, **`DurationUtil.format`** —
  names, enum and timestamp labels, case references, durations. Never a raw UUID.
- **`StyledLog`** — console output, as plain text through the server's own
  `java.util.logging.Logger`. Logging goes through `StyledLog` with that logger, never a raw
  `Logger` call, so the `logging.level` gate applies. A class takes the `Logger` in its constructor
  where it is built with one, and reads `plugin.plugin().getLogger()` off its feature's host
  otherwise. No `ComponentLogger` and no slf4j: the server's logger is
  the one operators read and filter. A failure is `StyledLog.error(logger, prefix, message,
  exception)` or `warn`, never `printStackTrace`, and never `exception.getMessage()` in the text:
  the logger prints the exception. An expected, handled failure on a path that repeats is
  `StyledLog.warnExpected`: one line, with its trace only at verbosity ALL. `ConventionTest` fails
  on exception text in a `StyledLog` statement without the Throwable, and `RawLoggerCallTest` on a
  raw `Logger` call outside `StyledLog`. A UUID is the right thing there.

## Attribution

A fight holds every hit between everyone drawn into it, so **nothing about one death may
be read off the whole fight.** Doing that named bystanders as murder suspects in
production, and the cleanup had to be run by hand against the live database.

It also outlives the people who leave it — a fight stays alive while anyone in it keeps
swinging — so **nothing about one death may be read off the whole fight in time either.**
A punch thrown twenty minutes earlier by somebody who had walked away was still charged
when a cactus finished the job.

Scope to the victim and to the exchange, through the `investigation.attribution` package:

- `CaseAttribution.resolvePerpetratorIds(fight, victim, rule)` — who the case names. The
  killer always, when a player dealt the blow; anyone else who dealt at least a fair share of
  the damage, whoever dealt the blow. A hazard a player put them in the way of is that
  player's blow - see Hazards below.
- `CaseAttribution.attacksOnVictim(fight, victim, rule)` — hits that landed on them inside
  the window. What a suspect screen counts and reads a weapon off.
- `attacksInvolving(fight, victim)` — the case file. Hits with them on either end, so a
  detective can tell a murder from a fight somebody lost.
- `caseParticipantIds(fight, victim)` — who the case can honestly say was part of it.
- `LethalAttacks.lastLethalOn(...)` — which hit killed them. The *last* one, and it must
  have landed. Three call sites used to answer this differently.

`AttributionRule` carries the two numbers — the window and the share — and comes from
`AttributionRules.from(configSupplier)`, never a captured value. These are deliberately
**not** in `api/`: they are the policy deciding who gets arrested, and it is policy the
server tunes, so publishing the formula would make every adjustment a breaking change. The same
holds for `KillingBlows`, `KillCredit`, `HazardBlame`, `WhoAnswers` and `LastingHarm`.
`LethalAttacks` stays published: it carries no number a server tunes.

A **fair share** is all the damage dealt in the window, divided by the number of dealers:
each player behind some of it, and the world as one more when it did any. Measured as a share and not a fixed amount, because eight people killing
somebody together are an eighth each and any fixed bar excuses all of them. Caused counts: the
damage of a fall belongs to whoever launched them, so a tap on the way down is not a share of it.

**A blow is written as the health it took, not as how hard it was** (`FightRecorder.taken`).
A fall of thirty blocks onto somebody with one heart left is one heart of harm. Written as thirty,
it swelled the total a share is measured against, and whoever had beaten them down to that heart
was not named. A hit stored before this was written keeps its raw damage, so an old case
recomputed on load can hold both.

**The world is a dealer, and the one never named.** A creature, a fall nobody sent them on, a
cactus: their damage counts in the split and nobody answers for it. The rule is the same whoever
dealt the killing blow. It used to run only when a player had, so somebody beaten to their last
heart and finished by a zombie was nobody's murder. Without the world in the split the gate could
not simply go: a tap before a fall of the victim's own was all the damage any player did, and a
murder. A case can therefore open with no player killer; its self-defence flag is then false, and
each suspect is still judged by `wasDefending`. A death like that between two duellists names
nobody: the duel's hits were lawful as they landed.

`wasLethal` is stamped by `KillingBlows` when the victim actually dies, and by nothing
else. It used to be guessed at damage time from `health - finalDamage <= 0`, before the
event had finished resolving, so every hit a totem or a later handler saved somebody from
was recorded as having killed them. The blow it stamps is the last hit on them since the blow that last killed them: read through
blame's filter, which reads the life the killing blow ended, a blow not yet marked was never found,
the death before it was stamped again, and a duel ended by a death followed at once by a kill between
the two opened no case.

**A creature's hit is written, as nobody's.** A zombie's bite is an `EntityAttackDto` and a
skeleton's arrow an `AnonymousProjectileAttackDto`. Written nowhere, a death a creature caused was
stamped onto the last player to have hit the victim in the window, and opened a case against them.

**A death that opens no case still marks its killing blow** (`FightRouting.afterDeathThatOpensNoCase`).
A fight outlives a duel or a consented killing, so `DeathInvestigationListener` stamps the blow in
the open fight before it returns, and the dead player starts afresh with everybody, as after a death
that opens one (`FightDtoImp.forget`): no exchange with them is kept, so the next blow on them is told
as a first blow. A notice telling somebody else they may defend them is kept: whoever stepped in while
they lived is still their defender, and the rule refuses a step-in that began after they died by
itself. A notice that names the lives it was told in is kept too, whether it told of their attack or
told them they may step in: it proves a step-in of the lives it names and of no others, and the prune
lets it go once nothing can need it (below). One stored before lives were kept, or one about a pet's
attack when the pet dies, is forgotten at the death, as it always was. The fight then goes on
without the hits no rule can read any more, as one a case took does (below).
`CaseAttribution.attacksOnVictim` and `SelfDefenceResolver` both start after the victim's earlier
death. Unmarked, a duellist's hits counted as a share of somebody else's later murder of the same
player, and the duel's opening blow read as the start of a later killing. A suicide marks nothing,
since self-damage is not in the fight. In a fight recorded with lives the hits from before one are
still of the life it ended, so blame and self-defence count none of them for a later death; in one
stored before lives were kept they can still count.

**A duel ends when either duellist dies, whoever or whatever killed them.** `DeathInvestigationListener`
tells `DuelManager.playerDied` of every death, after it has asked `CrimeScope`, which needs the duel
still standing. It used to tell it only of a death the other duellist was named for, so a death
nobody could be named for - the tail of a burn, lava, a fall of their own - left the duel running, and
the survivor free to kill them again after the respawn with no case. `end-on-death` switches it off.

**A duel ends when somebody outside it gets involved**, whichever way the hit went: a third player
hits a duellist, or a duellist hits a third player. The recorder tells `DuelManager.judged` of each
hit somebody answers for, with the answers it stored, so the outsider is whoever `WhoAnswers` says:
the owner of the wolf, whoever lit the TNT. Only a crime ends a duel. A hit nobody answers for never
reaches it, and a lawful one - between the two, or on somebody who consented - changes nothing. The
hit is judged before the duel is told, so it is a crime in the record and the duel was still
standing when it was judged. Without this, two players could agree to kill a third, have one of them
duel the victim, and leave that one covered while the other helped. `end-when-interrupted` switches
it off.

**Each duellist then has a short grace against the other** (`interrupted-grace-seconds`,
`interrupted-grace-hits`): a swing already on its way when the duel ended is no crime. `CrimeScope`
asks `DuelManager.coveredByDuel`, which is the duel or the grace. Asking uses nothing up; a pardoned
hit is counted as the recorder records it. All three are shown a flashing line above the hotbar
(`ActionBarAlert`), since a chat line is easy to miss in a fight.

**A fight and a duel each show a bar** (`FightBars`): a boss bar at the top of the screen, one per
player, naming who they fight and counting down. It is pulled once a second on the main thread from
`CombatState.fighting` and `DuelManager.duelOf`, never pushed: a fight ends by the clock with nothing
to tell anybody, and a duel ends in six ways, so asking is the one path that cannot miss an end. A
boss bar and not the action bar, which a flash, a clue and chat lines already use. When a bar goes
the end line flashes (`FIGHT OVER`, `DUEL OVER`), except after an interruption, which flashed its own:
`DuelManager.takeFlashed`, whose mark the bars also take while a player is not in or just out of a
duel, so one they never saw cannot swallow a later end. An opponent who logs out stays on the bar: the
fight still holds the player in combat. `fight-bar` in `investigation-lifecycle.yml` and `duel-bar` in
`duel-config.yml` switch them off; `onDisable` hides every bar.

A player told they may step in sees a bar too, while they still may and are in no fight or duel of
their own: `DEFEND Carl from Bob`, counting down to the end of the attack, and once Bob has killed
Carl, the grace (below). It shows only while `SelfDefenceResolver.stepInWindow` says a first blow of
theirs now would be judged as defending, through the code the judgement runs, so the bar cannot
promise what the rule will not keep. When it goes to nothing, `TOO LATE TO DEFEND Carl` flashes; when
it gives way to the fight bar, they stepped in, and nothing flashes. `fight-bar` switches it off too.

**Every hit says who answers for it, as it lands.** Three things are known only at that moment, so
the recorder works them out once and they are kept on the attack and in its row (V9):

- **Who answers for the attacker** (`AttackDto.answeringAttacker`, `answeringAttackerUuid`):
  the player who dealt it, the owner of the pet, the shooter of the projectile, whoever lit the TNT or
  put the victim in the hazard. Empty when nobody does, and NULL in the column: a creature, a fall
  of their own, TNT set off by redstone.
- **Whose side the victim is on** (`answeringVictim`, `answeringVictimUuid`): the victim, or
  the owner of the pet. Striking somebody's wolf is striking them, whether or not it ever bit back.
- **Why it was no crime** (`AttackDto.lawfulness`, the `lawfulness` column, V13): `CrimeScope.judge`,
  asked of those two, there and then. `CRIME`, or the reason it was not: `DUEL` between them, `CONSENT`
  from the victim, `PLACE` that makes no case. `wasLawful()` is any reason but `CRIME`. A row from
  before V13 that was lawful reads `UNKNOWN`, since the old column kept only yes or no; a value the
  plugin does not know reads as `CRIME`.
- **Which life of each side it is of** (`attackerLife` and `victimSideLife`, `OptionalInt`s, V12). A
  life is a number: how many times that player had died since the server started. `PlayerLives` keeps
  one counter per player who has died, never lowers it, and keeps it for as long as the server runs; a
  restart starts it at 0 again, which is safe because a fight never outlives a restart and two numbers
  are only ever compared inside one fight. `attackerLife` is the life whoever answers for the hit was
  in when its harm was begun: the life they are in now, less each death from the tick it was begun to
  the tick it lands. A death on the very tick the harm was begun came after it: a dead player begins
  nothing and nobody comes back on the tick they died, so a Fire Aspect blow, an arrow or lit TNT whose
  author dies later that tick is of the life that ended. Somebody who died on the tick it lands is dead
  as it lands, so harm of theirs written after their death on that tick - a blow of a body killed
  this tick, landing after it - is of the life that just ended, and so is a pet's bite while its owner is dead. Only
  deaths within `PlayerLives.HORIZON` (an hour, on the wall clock) are counted, and a pet acts for the
  life that ended only within it of the death: so nothing is ever written as of a life more than the
  horizon after the death that ended it, which is what lets a fight let go of it. When harm was begun is
  `LastingHarm.Applied.appliedTick` (a burn handed over from lava keeps the life of the knock that
  sent them in, `Applied.attackerLife`), a fall or a hazard after a knock the life of the hit that
  knocked them (`HazardBlame.Contact.attackerLife`: the arrow's, the TNT's, the wind charge's, never the
  landing's),
  `ShotMeta.firedTick` for a shot and `ShotDetails.firedTick` for a miss, the thrown tick of a wind
  charge's burst, or the age of what was set going (`HarmBegun`: a projectile, lit TNT, a cloud, a
  falling block). A blade, a rod's pull, a crystal, lightning and a bed or anchor are begun as they
  land. `victimSideLife` is the life whoever's side the hit is on is in as it lands: the life that
  just ended for a hit on their pet while they are dead, or on them after their death on that tick.
  An owner who is only offline has not died. A hit nobody answers for holds 0 as its `attackerLife`,
  which nothing reads. Not knowable, and read as begun as it lands or by what the age says: harm
  begun before a restart, harm begun more than an hour before it lands (only that hour's deaths
  count), a projectile's age in a chunk that is not ticking (`getTicksLived` does not advance there),
  or while the game is frozen with `/tick freeze` (nothing ages, so harm set going before the freeze
  reads as begun later by its length), harm begun as it lands that something in flight set going - an
  end crystal set off by an arrow, lightning called down by a Channeling trident: the blast and the
  bolt are begun as they land, since nothing at that moment says when the arrow or the trident was
  thrown, so an author who died while it flew is written in the life they came back to -,
  a gun's bullet (begun as it lands), a miss whose firing was not seen (taken as fired as it passed;
  a miss is recorded a tick or more after it passed, and each side's life is read as of that tick,
  every death since taken off),
  and a deflected projectile, which keeps its age: its deflector answers for it, counted from when it
  was first fired. A gun's miss is fired at WeaponMechanics' shoot event, not when the round ends.

Every hit written says both lives, set together (`RecordedAttack.inLives`; `describe`, `MissedShots`,
and `AttackRowMapper.copy` keeps them). Empty is a hit stored before V12, NULL in the columns. A row
holding a life below zero, or only one of the two, is read as stored before lives were kept: it costs
only that row, and the load says once how many rows held one (`AttacksModule`), as it does for a
step-in notice (`FightModule`).

`WhoAnswers` is the one rule for the first two. It was asked in five places and answered five ways -
the kill limit knew about arrows, pets and TNT, the death about pets, the recorder about pets, and
blame and the combat check each worked an owner out again from the fight - and most of the bugs in
this area were two of them disagreeing. What judges a recorded hit reads the stored answer: blame,
the kill credit, self-defence, the suspect screens, `CombatState`, `FightRouting`. What has to act
before a hit is recorded asks `WhoAnswers`: the kill limit's block and the death's own checks. A
replay still reads the attacker a hit names, because that is who was there.

**The server's own answer is asked first** (`WhoAnswers.forDamage(source, damager)`). A damage source
carries a causing entity, and it knows what the entity that dealt the damage does not say: who set
off an end crystal, whose lingering potion a cloud came from. Asked of the damager alone, each was
nobody's, so a kill by one opened no case and did not count, and a death by one inside a duel was not
the duel's. Where the server names nobody, the damager is asked through `forAttacker`, whose list
also knows lightning: the damage names only the bolt, and the bolt keeps the player who called it
down with a Channeling trident. Read from the server's code for 26.3, the server names nobody for a
dropped anvil or falling block, a bed or respawn anchor explosion, and placed lava or fire. The
plugin learns the first two itself (`BlockKillListener`), since each was a way to kill with no case:

- **A bed or respawn anchor blows up on the tick it is clicked**, so the click is noted for that
  tick with its block (`SetOffBlasts`), and the recorder writes a blast that came from that block as
  TNT somebody lit is written. The hazard rule is told of it as of TNT, so a fall it throws them into
  is the blaster's, not whoever hit them before. Several players can click on one tick; each blast is its own block's.
  A blast the server gives no place for is nobody's, even when only one player clicked one that
  tick: nothing says it was that block.
- **An anvil or a dripstone is whoever made it fall**: placed it in the air, or broke the block that
  held it, with the block starting to fall in that column within a few ticks (`DroppedBlocks`, which
  the listener tells; it keeps no state of its own). The falling block
  carries their id while it falls (`WhoAnswers.DROPPED_BY`), and is gone when it lands; nothing is
  written on the anvil as it stands. One a piston, redstone or an explosion dropped is nobody's, as
  TNT set off by redstone is.

Placed lava and fire stay nobody's.

What follows from it, with no code of its own:

- **The same player on both sides is their own business**, and is written nowhere: hitting yourself,
  your own grenade or TNT, your own pet, your pet turning on you. The death asks the same thing once
  (`killerId.equals(victimSide)`) and opens no case.
- **A pet's kill is its owner's**, and an owner and their pet are one dealer in the split and one
  side of an exchange. When the pet is itself the deceased its blows are its own: killing a dog that
  bit first is defence. A pet has no life of its own in the numbers - a hit's lives are its owner's -
  so a pet killed is judged on its own blows and the blows on it, whatever life of its owner they are
  of.
- **While a player is dead, their pet acts and is struck for the life that just ended.** Its bites
  then are of that life (`attackerLife`), and a blow on it then lands on that life (`victimSideLife`),
  both stored as the hit is written. Neither opens the owner's next life.
- **A pet does not die with its owner.** Where a pet's fight with somebody was still going when its
  owner came back to it, the owner's next life carries that exchange on: for that owner and that
  somebody, the two lives are one exchange. Precisely (`PetFights.carriedInto`, the one definition
  routing and the rule both read), life ℓ of an owner carries on into a later life for one opponent
  when the last hit of ℓ between the owner's pet and the opponent - its bites, the blows on it, those
  while the owner was dead among them - and the first later hit between the owner's side (pet or owner)
  and the opponent in a later life of the owner's are no further apart than the lull window. That later
  life is the next one with a hit between the two, whichever number it is: a life the owner died in
  again before anything of it was written is passed over. The opponent must still be in the life they
  were in at the pet's last hit: a pet's fight with somebody who has died since carries nothing on. A
  duel's hit starts nothing and carries nothing on, so it bridges no lull (`Openers`, below). And so on from the later life. `SelfDefenceResolver` judges the joined lives as one
  exchange (the rule below), so whoever opened the pet's fight is the one who opened it, whichever
  blow lands first after the owner is back. The blow that carries it on is no first exchange and tells
  nobody (`FightDtoImp.continuesAPetsFight`, asked last, with the window
  `FightLimits.exchangeLullMillis` reads from the same setting the rule uses; a window of zero is any
  lull, for both), and the pet's fight holds its returned owner in combat (`CombatState`): somebody
  whose wolf is fighting is in combat. After a lull longer than the window, the owner's first blow
  opens an exchange of its own.
- **Lit TNT is its lighter's hit.** A TNT killing opens a case and counts as a kill. It is still an
  `EntityAttackDto`, since no player was the attacker. So is a crystal somebody set off, lightning
  they called down and a potion cloud of theirs (`CaseAttribution.isIndirect`; `isExplosion` is the
  ones that blow up, for the fight notice's wording). A trap the victim sets off has no lighter and
  names nobody. A shot written with no shooter on it, whose archer had left the world when it
  landed, is no such attack though its archer answers for it: it is a shot (`CaseAttribution.isShot`),
  leaves the bow and what it threw, and is told as a shot.
- **Thorns is nobody's, and no swing.** It is an `EntityAttackDto` named `CaseAttribution.THORNS`
  that nobody answers for (`FightRecorder.recordHit`), and leaves no evidence
  (`CaseAttribution.leavesEvidence`). Its wearer did nothing: whoever struck them hurt themselves on
  it. Answered by the wearer, a player attacked while wearing it was charged with their attacker's
  murder, and its first prick read as the wearer opening the fight. It moves nobody the hazard rule
  hears of, so a knock before it still stands. A row stored when it named its wearer reads back as
  nobody's (`AttackRowMapper.fromEntity`). Written as a swing, the case showed a blow with whatever
  the wearer held and laid that at the scene.
- **Evidence is taken in turns, the killer's first** (`ClueCollector.inTurns`): one from each
  player before a second from anybody. A scene holds `max-item-clues` and takes them from the front;
  in the order the blows fell, four swings of one sword filled it and the killer's axe left nothing.
- **Blows that landed come first, and a miss speaks only for somebody whose landed blows left no
  clue** (`ClueCollector.Evidence.ordered`). The killer's turn is first, and holds their landed
  evidence, or their miss when their landed blows left none: a landing somebody was launched into
  leaves nothing of its own, so the rod that pulled them is the launcher's evidence and is not cut
  from a full scene. Then the others' landed evidence in turns, then the misses of players whose
  landed blows left no clue. "Left no clue" is what becomes a clue, worked out before the order: an
  item whose bytes cannot be read or that no driven clue takes leaves nothing, so the player's miss
  still speaks for them and the case still opens.
- **An attack made with no item leaves evidence of its own.** A case with no item clue is refused,
  so `ClueCollector.collectEvidenceFromFight` gives bare hands, a pet's bite and lit TNT an
  `EvidenceItem` with no item bytes, one for each player behind any: `UNARMED`
  (`driven-clues/unarmed.yml`, a chipped tooth), `BITE` (`bite.yml`, a tuft of fur, owned by the
  pet's owner) and `EXPLOSIVE` (`explosive.yml`), which every indirect attack leaves. Evidence with no item is matched on its attack
  type alone. Without them a killing by fists, by a wolf or by TNT alone opened no case.
- **A first exchange is between whoever answers on each side** (`FightRouting`,
  `FightDtoImp.hasExchanged`). An owner and their wolf open one exchange, and lit TNT opens its
  lighter's. `FightStartNotifications` tells those two, names a pet as its owner's
  (`fight.pet-label`), and has a line for a pet and for explosives. A step-in notice still names who
  was there - the wolf - so killing the wolf is covered and killing its owner is not; for TNT that
  is the lighter.
- **A lawful hit is in the record and nobody's to answer for** (`CaseAttribution.answerableFor`).
  Its damage counts in the split as the world's does.
- **Only a duel's hit opens no exchange** (`Openers`, in `investigation.fight`, which every rule that
  asks who struck first reads: `SelfDefenceResolver`, `PetFights`, `FightDtoImp`, `CaseAudit` and the
  fight notices). A hit on somebody who consented, or in a place that makes no case, opens one:
  consent spares the attacker a charge, and does not make the one they struck the aggressor when they
  answer. Read as opening nothing, a consenting player who struck back was the one who started it,
  and was charged with the killing. A lawful hit stored before V13 (`UNKNOWN`) is read per pair: a
  duel when the other side landed one too, consent when not. A fight opened in a place that makes no
  case tells nobody (`FightStartNotifications.tells`): nothing there is a crime to promise about.
  So `CrimeScope.judge` asks the region before consent, and a hit on somebody who consented in such a
  region is the place's. A duel is still asked first.
  `FightDtoImp` keeps no exchanged pair for a duel's hit, so the first blow after a duel ends is told as a first blow, to the
  player struck and to whoever is near enough to step in. So a duellist is not
  named when an outsider kills their opponent, and a blow struck inside a duel cannot be read as the
  opening blow of a killing after it ended. A duel can begin after the first blows and run out
  mid-fight, which is why this is a fact about each hit and not about the fight.
- **Everyone on either side is in the fight** (`FightRouting`), so somebody whose wolf is fighting is
  in combat and cannot start a duel, end one or change their consent.

A hit stored before V9 has none of the three, and answers for its own attacker as it always did. A
pet's bite from then still names the pet, whose wanted point sits on a record nobody owns. A hit stored
before V12 says neither life, and is judged as it always was (below).

**The death asks the recorder what the victim was last hit by.** A death follows its damage on the
same tick, and `FightRecorder.lastHitOn(victim)` is that hit: who answers for it, and
whether it was written. It is the one lookup for everything the death itself cannot say - a gun's
shooter, whoever launched them into a fall, their own grenade. When nothing was written - a plugin
set their health to zero - the death has the recorder write a blow nobody dealt
(`recordUnattributedDeath`), before the fight is closed, so there is still one recording path, and
that is what `KillingBlows` stamps. Without it the last hit on record was stamped, and whoever had
hit them last was their killer.

`SelfDefenceResolver` is recomputed on load, so the stored `self_defence` column is a
cache. Keep it that way: it was the source of truth once, and every case decided under
a wrong rule kept its wrong answer for good. It takes the same `AttributionRule`, but reads
the window as the longest **lull** between the two players, walked back from the death -
not as a flat cutoff. A punch from somebody who walked away twenty minutes ago still
decides nothing, and a fight that never stopped keeps its opening blow however long it
ran. Cut flat, the opening blow of a 45-second fight fell outside, and whichever blow
followed was read as the start.

**A fight recorded by lives is judged by them.** Which mode a judgement uses is read off one hit: the
killing blow for a death, the opening blow for `mayStepIn`. It is recorded when that hit carries both
lives. A fight is recorded under one version, so one hit speaks for all of it. Nothing is counted from
where deaths sit in the fight: two hits are of the same life of a player when their numbers are
equal. A death the prune left out, or one the fight never held, moves nobody's life.

**Recorded, the rule is** (`SelfDefenceResolver.wasDefending`). A "party" is a player in a set of
their lives; lives a pet's fight joined (above) are one set.

1. **The deceased's lives** are their side's life on the blow that killed them, with the lives before
   it their pet's fight with this participant joined to it. A pet's are none: a pet dies once and is
   judged on its own blows, so no life is compared on its side.
2. **The participant's lives** are their lives on every hit between them and the deceased's lives,
   either way: on the deceased or the deceased's pet, or from them on the participant or the
   participant's pet. A duel's hit is nobody's (`Openers`). They are grouped: consecutive lives the participant's
   pet's fight with the deceased joined are one group.
3. **Each group has its own exchange** with the deceased's lives: the hits between the two whose life
   on each side is in its set, walked back from the killing blow as always - the longest lull, and a
   miss counts. A group whose exchange was over by then decides nothing, as a punch from twenty
   minutes earlier decides nothing.
4. **The participant is cleared only if they were defending in every group whose exchange was still
   going**: the deceased struck first in it, or the participant stepped in for somebody the deceased
   was attacking. What somebody did before they died is not wiped out by dying.
5. **Stepping in, in one group of the participant's.** The defended person's lives are the life the
   deceased's blows on them landed on, before the participant's first blow, with the lives their pet's
   fight with the deceased joined to it. The participant must have been told by a notice whose
   attacker's life is one of the deceased's, whose victim's life is one of the defended's and whose
   bystander's life is one of the participant's (`StepInNotice.lives`; a notice that names none proves
   nothing in a fight recorded with lives). The latest of the defended's lives must not have been
   ended by a blow before the participant's first blow, but for a grace: a blow of the deceased's that
   was a crime, no more than `step-in-grace-seconds` before it (`AttributionRule.stepInGraceMs`,
   shipped 10, never longer than the window); the participant must not have been trading blows with
   them; and the deceased must have opened on them: struck first, with a blow that was no step-in
   against them (below). So a step-in begun past the grace after the defended died, or after they died
   at somebody else's hand, defends nobody: the life the deceased was attacking was over, unless their
   pet's fight carried it on. The grace is judged at the first blow, as every step-in is, so a burn
   begun in time that kills later is in time.
6. **Telling is the judgement asked in advance, and no more than the telling it always was.** In a
   fight recorded with lives, `mayStepIn` tells a bystander only when both hold: they are trading
   blows neither with the attacker nor with the one they would defend, in the lives they are in (the
   telling it always was), and, supposed told now and striking the attacker dead at that moment with a
   hit of the lives the opening blow is of, `wasDefending` would clear them, asked through the same code
   the judgement runs. So it tells no more than either. The player struck is told they may defend
   themselves only when their striking the attacker dead at once would be judged so
   (`SelfDefenceResolver.mayDefendThemselves`); otherwise they get `fight.started-victim-no-promise`,
   which promises nothing. So a bystander who opened on the attacker, died and came back while that
   exchange is still going is not told; nor one whose step-in would carry on a wolf's fight she opened;
   nor a victim who opened on her attacker in a life whose exchange is still going. A promise holds at
   once: a step-in later is judged by the lulls as they stand then. A fight stored before lives keeps
   the telling it always had. The life a live bystander is in is the one the server knows
   (`PlayerLives.life`); read back, it is `HitLives.present`.
   **A live fight is told of every death of a player in it** (`FightDtoImp.lifeEnded`, from
   `FightRecorder.died`, which the death calls first), whether or not it holds the blow: their
   own TNT, a death somewhere else. So the life the fight shows a player in is the life they are in
   (`FightDtoImp.presentLifeOf`, which `CombatState` and routing read), harm left behind before such a
   death is not of the present life - it starts no exchange, tells nobody, and does not hold its author
   in combat - and the death ends every exchange they were in, so their next blow is a first blow. A
   hit can land in a fight that never held them, or a fresh one once the fight of their death is gone:
   the recorder and a missed shot hand routing the life each side is in as the hit lands
   (`FightRouting.recordDamage(..., lifeNow)`, which has no form without it), and the fight is told of a life it has not seen a
   player in before the hit is read, so harm left behind is known as such there too. The telling reads
   the life a live fight holds, not only its hits. When a fight goes on after a death, which pairs have
   exchanged is read again by the lives it holds (`FightDtoImp.replayExchanges`), so a death it holds no
   blow for is not undone.
7. **A hit of a life that ended starts nothing in a later one.** Only a hit of the lives the fight
   shows both its sides in, that carries on no pet's fight, starts an exchange and tells anybody
   (`FightDtoImp.isOfPresentLives`, `continuesAPetsFight`, `FightRouting`). A hit holds a player in
   combat only on the side of it that is of the life they are in, or their pet's fight that went on
   while they were dead (`CombatState`): somebody burning from a dead player's fire is held, and the
   one who lit it is not, back in a life of their own; whoever strikes a dead owner's wolf is held,
   and so is its owner once back.

Dana opens on Bob, Bob sets her alight, Dana kills Bob, and his fire burns her to death, or does most
of her harm before Carl lands the last blow: Bob was defending himself, in the one life he fought her
in. Had Bob opened on Dana and then died, his exchange with her still going when the Bob who came
back was attacked by her and killed her, he is not cleared: he opened on her in one of the lives
he fought her in.

Blame, the share and the kill credit read the lives of the deceased alone: they count the hits on the
life the killing blow ended (`CaseAttribution.attacksOnVictim`), so a death the fight does not hold
ends what counts as well. A burn left behind is still Bob's blow and his share. Whether Bob gets a
wanted point for it, and whether it counts as his kill for the limit, is `wasDefending`'s.

Bob's wolf bites Dana while Bob is dead, Dana strikes the wolf, and Bob, back, kills Dana. The wolf's
fight never stopped, so Bob's two lives are one exchange with her, and whoever opened it decides:
Bob, or his wolf, and he is not cleared; Dana, and he is. Should the wolf kill her before he is back,
or once he is back without his landing a blow, the same exchange is judged. Only after a lull longer
than the window between the wolf's last blow and his return does his next life open an exchange of
its own.

Known, and unchanged: a notice of a pet's attack names the pet as the attacker, so it covers killing
the pet and never its owner, as a step-in notice always has.

**A fight stored before lives were kept is judged as it always was.** Its killing blow has no counts,
so the participant's exchange is cut only at the deceased's earlier death, and the defended's at the
defended's, line for line as before lives were kept: the order of old rows around a death inside a
second or two is not reliable, and in production a killer's own death stamped a second before his
killing blow made him the one who struck first. So no stored case changes its self-defence verdict
because of lives. With no earlier death in a fight, the two modes give the same verdicts, and a fight
whose deciding blows say nothing of lives is judged in the old mode whatever its other hits say
(`SelfDefenceFencesTest`, thousands of seeded random fights each). Other changes still reach stored cases
on load: not clearing somebody as the defender of a player they were themselves hitting, and the case
file and participants starting after the victim's earlier death. This old mode stays, with the five
nullable life columns: production holds cases stored before lives were kept, so it is not dead code
to remove.

Self-defence is judged **per pair**, never per case. The case flag answers for the
killer alone; `wasDefending` asks the same question of any participant, and the
wanted award skips exactly those it clears — A charges B, B runs and charges
C, C kills B: C's point is waived, A's is not. The killer stays on the perpetrator list
either way, because a case opens exactly when blame can name somebody and a self-defence
killing is still a death the police work out.

Defence covers **somebody else** too. `wasDefending` also clears a participant who stepped in
against the deceased while the deceased was attacking a third person: the deceased opened that
exchange, and it was still going when the participant's first blow landed. Players near the
opening blow are told they may step in, and who is told is `SelfDefenceResolver.mayStepIn`: the rule
itself, asked of the step-in before it happens - so the notice cannot promise what the rule will not
keep. Nobody trading blows with the victim is told: a second attacker joining in does not make the
first the victim's defender. Nor is anybody trading blows with the attacker. `wasDefending` asks the first of those
itself as well, at the blow the participant stepped in with: a fight stored before nobody like that
was told can still hold such a notice, and the rule must not lean on who was told. That changes the
verdict on those old cases when they load, which `/hs admin audit` then finds.
`AttributionRule.DEFAULT` is the shipped file's rule, defending others included, and a test reads the
file to hold it.

**A step-in opens nothing against the one stepped in against** (`SelfDefenceResolver.defendedFrom`).
The deceased striking first clears nobody when that blow was a told bystander stepping in against the
participant for somebody the participant had opened on. Read as an opening blow like any other, an
attacker who killed whoever stepped in to stop them was cleared as defending themselves, was told they
might, and other bystanders were told they might defend the attacker. The same question is asked
wherever the rule asks who opened on whom, so stepping in for the attacker defends nobody, and a chain
of step-ins is followed back, each time to an earlier blow. It is asked of both modes, so a fight
with no earlier death still gets the same verdict from both. With `allow-defending-others` off a
step-in is an opening blow, and the attacker may defend themselves against it. The blow that steps in
tells its dealer `fight.stepped-in-line` and the attacker `fight.stepped-in-against-notice`, which
promises nothing, and nobody nearby is told they may step in
(`SelfDefenceResolver.defendedByOpening`). A wanted point keeps the grace it was filed with
(`ChargeJudgement.stepInGraceMs`, V14, zero included). A point filed before V14 kept none, an empty
`OptionalLong`, and is judged with the grace as it stands, as a point that carries no rule at all is
judged by the rule as it stands (`AttributionRule.of(judgement, current)`).
The kill limit reads `wasDefending` as well.

**Stepping in is defence only for somebody who was told.** `FightStartNotifications` records each
bystander it tells as a `StepInNotice` on the fight, and `wasDefending` clears a participant who
stepped in only when a notice names them, the attacker and the person they defended - and, in a fight
recorded with lives, the life of each of the three it was told in (V12): the attacker's and the
defended's off the opening blow, the bystander's from `PlayerLives` as they are told. A notice proves
a step-in of the bystander's life it names and of no other. A bystander who dies and comes back while
the same attack is still going is told again, by its next blow (`FirstExchangeObserver.onBlow`), in
the life they are in now; without that telling, stepping in in that life defends nobody. Harm a dead
attacker left behind tells nobody again: only a blow of the lives in the exchange now does. The rule had no
distance of its own, so it cleared somebody who stepped in from across the map and was never told.
Where a bystander stood is in no stored hit, so the notice is the only record of it. Notices are
saved with the fight in `StepInNotice` and loaded by `FightModule`; a bystander told twice of the same
attack keeps both, since the table's key takes when it was told. A row holding only some of the three
lives, or one below zero, is read as stored before lives were kept: it costs only itself, and the load
says once how many there were. A fight recorded before the notices were kept has none, so nobody in it
is cleared for stepping in.

Defending somebody else is a server setting, `allow-defending-others` in
`investigation-lifecycle.yml`, and it ships **on**. It rides on `AttributionRule.defendOthers`, so
`wasDefending` stops clearing a participant who stepped in and `mayStepIn` tells nobody - the two
answer together or the notice lies. Defending yourself counts either way.

The kill limit counts from `PlayerKilledEvent`, which `DeathInvestigationListener` fires right after
`KillingBlows`, because whether a kill counts is read off the killing blow. Counted from a death
handler of its own, the answer depended on which handler ran first. Anything else that needs to
judge a killing listens for the same event rather than handling the death itself. The event names
who the kill counts for as well, so no listener picks its own.

**A kill counts for everyone the case would name**, not for one killer. `KillCredit` reads them off
the fight by the rule `CaseAttribution` names suspects by, and `KillLimitListener` counts each one
it does not clear as defending. It used to count the server's own killer - whoever last hurt the
victim in the five seconds before they died - which is a different rule from the case's, so the two
told different stories: somebody punched who then walked off a cliff was nobody's murder and the
puncher's kill, and eight people killing somebody together were eight suspects and one kill. The
server's killer stands only where the fight holds no killing blow at all. A creature's kill is
nobody's, as the case says. `getKiller()` on the event is whoever dealt the killing blow, for what can name only one.

The limit blocks what moves somebody as well as what damages them: a blocked player's fishing rod
pulls nobody and their wind charge throws nobody. A fall somebody is sent on is a killing, so with
only damage blocked a blocked player could go on killing by launching.

**A death takes the fight as its case's record, and the fight goes on for everybody else**
(`FightDtoImp.carriedOnAfter`, called by the death once the killing blow is stamped). Taken whole, a
death in a brawl left the others in no fight: out of combat on the spot, and the next blow between
two of them read as the first, whoever had started it. What the deceased had done went with them
too, so somebody who beat a player to their last heart and then died was not named when a creature
finished that player. The fight carries on, the killing blow included, since every rule reads
a death from after the victim's earlier one. Blame, the case file and the evidence all take that
from `LethalAttacks.lifeEndingInDeath`, so they cannot disagree about where a life began; blame
keeps, besides, only the hits on the life the killing blow ended, by the lives stored on them. The
hits carried on are copies with ids of their own, made the way a stored hit is read back: a hit is
stored once, under one case. The deceased starts afresh with everybody: no exchange with them is
remembered, and no notice of them attacking, so the next blow on them is told as a first blow. A fight where nobody but the deceased
was ever hit leaves nothing behind.

It carries on without the hits no rule can read any more (`FightDtoImp.stillReadable`). A rule judges
the death of somebody living, so a hit recorded with lives is kept while one of its sides is a life
somebody is in now, or a life their pet's fight carries on into it; while it is between two lives
that each traded a hit with a present one, or between a life a kept notice names as its bystander's
and the life it names as the one they may defend (with the lives a pet's fight carries each on
through), which says whether a defender was trading blows with the person they defended; or while it is
the blow that ended a life traded with a present one, which says whether the defended was already dead
when somebody stepped in. A hit is kept for
what a judgement still to come can read, never for what might yet be written, with one exception: a
pet's fight. A life a pet fought in carries on by the first later hit between the two, so until that
hit comes it may still join a present one. It is kept while its owner may still be dead (no hit of
their present life yet) and the pet bites for it, and while a hit of the opponent's life can still be
written: within `FightPrune.KEPT_AFTER_A_LIFE` of the end of that life, twice
`PlayerLives.HORIZON`, since a hit's time is local wall-clock time read as UTC and a clock change of
an hour must not let go of what the recorder can still write. Both hits a carry is read from are kept
together, or another hit would be read in place of the one let go. Why nothing else needs keeping for
what may yet be written - harm a defender left behind, landing after they died, included - is set out
on `FightDtoImp.stillReadable()`. Each fact is worked out once per prune in one pass over the hits
(`PetFights.everyCarry` for the pets' fights), so a prune costs about the number of hits. When each
life ended is a fact the fight holds (`FightDtoImp.lifeEnds`, told of every death and noted from every
killing blow as it is added), carried on with the fight and let go `KEPT_AFTER_A_LIFE` after the end;
it is never read again off the hits the prune left, which once made every end look recent. A hit dealt or taken by a pet is kept while the pet lives. A hit stored
before lives were kept is kept while somebody on either end of it has not died since. The blow that
last killed somebody is always kept, since it is where the rules start that player's present life,
and where `HitLives.present` reads the life they are in. Because a life is a number on the hit, the
prune cannot shift one: `SelfDefenceFencesTest` plays thousands of random fights as production holds
them - four players, a second wolf for one owner, lawful bites, lulls of seconds to three hours, harm
left behind up to two deaths back within the horizon - and judges every death on that and on the whole list - self-defence, who was defending, who is
named, the kill credit, and who may step in at every hit - and they agree. Its fence v holds every
telling to the judgement: everybody who would be told they may step in, or defend themselves, and
strikes the attacker dead at that moment, a second later or five seconds later with no hit between, is
cleared. Its fence iii tells both fights of every death and compares who is told, as well as every
verdict; `build/fence-iii.properties` (`fights`, `length`) plays it larger by hand. Carried whole, a brawl that went on through many deaths held every hit since its
first punch and stored all of it again with each case. A death that opens no case prunes the fight it
leaves open by the same rule (`FightDtoImp.goneOnAfterADeathThatOpensNoCase`), keeping its id and its
hits: an arena whose deaths open no case grew by every hit. A notice told with lives is carried on
while a death of the attacker in the life it names can still be judged - a life being written of: the
life they are in, the one before while they may still be dead, or one their pet's fight carries on
into it or may yet - and while the bystander's life it names can still step in or has stepped in: a
life traded with a present one, or one that ended within `KEPT_AFTER_A_LIFE`, since harm a bystander
who died before acting left behind can still land and the notice is the only record they were told.
A blow finds the notices of its own exchange through an index (`FightDtoImp.noticesOf`), with no scan.
So a brawl holds the hits and the notices of the lives being lived, however long it goes on: ten
players at a hit a second, each dying once a minute and two bystanders told at every first blow, hold
a few hundred hits and about a hundred notices after three hours; wolves that never die and a player
who never dies hold a few times what the rule for hits stored before lives holds over the same brawl
(`FightPruneCostTest`, which holds those bounds, and a three-hour brawl under a tenth of its hits). What
a prune costs is counted, not timed: `CountedHit` counts each read of what a rule judges a hit by, so a
busy machine cannot fail the test. A prune of a fight ten times the size reads under twenty-five times
as much, and telling a bystander (`SelfDefenceResolver.mayStepIn`, asked for each player near a first
blow) reads under fifteen times as much for ten times the hits (`MayStepInCostTest`).
`CarriedFightTest` asks every rule of a carried fight and of the same
fight whole, and they must agree; notices told before the deaths are compared too, against every
notice told.

**A death tells both sides the fight is over** (`FightOverNotices`, `FightOverListener`). The death
asks `FightRecorder.died` who the player had an exchange going with (`FightDtoImp.exchangedWith`),
read before the fights forget them. Each survivor online is told at once (`fight.over-after-death-notice`)
where killing the dead player would be a crime for them (`FightOverNotices.warns`), since the line
warns that it is: not in a world that makes no cases, nor of somebody who consented, and after a duel
only when the death ends it (`end-on-death`) and killing them would be a crime once it is over
(`CrimeScope.judgeOnceTheDuelEnds`): a duel hides consent and the place,
and the dead player when they respawn (`fight.over-on-respawn-line`, once, forgotten on quit): their
next blow on any of them opens a new fight with them as the attacker. A pet's death tells nobody.

**Somebody is in combat from after their own death** (`CombatState`). A killing that opens no case
leaves the fight open, and whoever died in it was held in combat while anybody kept it going, so
somebody killed under consent could not withdraw it once they were back. And nobody is in combat
with somebody who has died since: neither their blows on the dead player nor the dead player's blows
dealt alive hold them, so the survivor told the fight is over is shown out of it. Harm the dead player
left behind still holds whoever it lands on. Where the fight holds the killing blow, a hit before it
was dealt alive; for a death elsewhere, only a hit in an earlier second (`CombatState`).

**Only somebody's attack keeps a fight going.** A creature's bite and a fall are written into the
fight, and `FightDtoImp.addAttack` does not count them as activity. When they did, somebody punched
once who then fought zombies stayed in that brawl, and `CombatState` kept them in combat, for as
long as the zombies kept coming.

`FightRouting` only decides that two players have first come to blows; it tells a
`FirstExchangeObserver`, and `FightStartNotifications` is the one production builds. A test routes
attacks with `FirstExchangeObserver.NONE`.

Whether killing somebody somewhere is a crime at all — investigation world, consent, a `/duel`
between the two, a WorldGuard region denying `murder-cases-flag` — is answered by `CrimeScope`
alone. A death, the kill limit's block and the fight notices all ask it there; asked separately,
each with its own list of exceptions, the notices promised "no wanted point" in worlds that never
open a case.

## Hazards

A fishing rod pull and a wind charge deal no damage, and a punch that sends somebody off a ledge
deals a punch's worth. The landing kills, and a landing has no attacker. So the case named nobody
and the kill went to whoever punched them last. **A hazard that hurts somebody just after a player
knocked, pulled or launched them is recorded as that player's hit** - a `HazardAttackDto`, which
blame, the killing blow and self-defence read like any other attacker's attack.

`HazardBlame` decides, in ticks, because an attack's timestamp resolves to a whole second:

- **A fall they were sent on.** They left the ground within `hazard-kill-start-seconds` of the hit.
  Whatever hurts them until they land is the hitter's, for up to `hazard-kill-max-flight-seconds`.
- **A hazard that starts at once.** On the ground, a hazard has to start within
  `hazard-kill-start-seconds` of the hit or the landing. Once started it counts for
  `hazard-kill-window-seconds`. Lava and fire are one hazard for this.
- **The short start is the point.** With one flat window, somebody tapped could walk into lava a few
  seconds later and have the other player charged. Do not merge the two numbers.
- **Not when they went the other way.** Time cannot tell somebody knocked into lava from somebody
  hit beside it who walked in. The server says which way a hit sent them only in its knockback
  event, just after the hit on the same tick, and a rod pulls toward its holder; `HazardBlameListener`
  tells `HazardBlame.pushed`. A hazard on the ground, or leaving the ground, is then not charged
  when they are behind where they stood, measured along the push, by half a block or more. It only
  ever clears: a hit with no direction known, a push straight up and somebody who barely moved are
  judged on time as before. A fall they were already sent on is not judged by where it lands.
- **A fall belongs to whoever started it.** A hit on somebody already in the air is its own damage
  and takes nothing over.
- **The hitter is whoever answers for the hit:** the player who dealt it, the owner of the pet,
  whoever lit the TNT. `FightRecorder.movedBy` tells `HazardBlame` in one place.
- **A landing is as lawful as what sent them.** `HazardBlame.Contact` keeps why the knock was
  lawful, if it was, and the hazard's hit takes it. Asked again at the landing, a duel that ran out during the
  fall made a crime of it. The death reads the same answer off `LastHit.lawfulness` before it asks
  `CrimeScope`, and the fight notices read it off the opening attack: nothing asks again
  what a recorded hit already says.
- **Being moved by anything else wipes the slate:** a creature's hit, TNT nobody lit, their own wind
  charge or projectile, an ender pearl, a teleport command.

**Harm that lasts belongs to whoever applied it, until it ends** (`LastingHarm`). A burn, withering
and poison hurt again and again with no attacker on the damage. The server says who began it only as
it is applied, so `LastingHarmListener` notes it then and the recorder asks `LastingHarm` before the
hazard rule (`FightRecorder.chargedWith`, the one place both are asked):

- **A burn** is whoever set them alight, from the one ignite event: a Fire Aspect blade, a flaming
  arrow, lightning somebody called down. It lasts as long as the fire they lit. A creature setting
  them alight ends it; stepping through a flame while still burning does not.
- **A burn lava or a fire left** is whoever knocked them in. When the hazard rule charges lava or
  a fire to somebody, the recorder hands the burn to `LastingHarm` as theirs, for as long as the fire
  it lit: lava leaves fifteen seconds, and the hazard rule counts five. A tick of a burn they
  already had hands nothing over.
- **Withering and poison** are whoever applied the effect. The event that applies one says only how
  it came, so whose it was is noted from the splash, the cloud or the arrow's own hit, each of
  which comes just before on the same tick. Curing it ends it.
- **Each tick is a `HazardAttackDto`** under `FIRE`, `WITHER` or `POISON`, as lawful as it was when
  it was applied.
- **Poison hurts as plain `magic`**, which other things deal too. It is charged only while a poison
  somebody applied is still running.

A burn used to be a hazard that started just after a hit, charged for
`hazard-kill-window-seconds`. Fire Aspect II burns for eight seconds, so its last three were
nobody's: a duellist who died in them died outside the duel, and outside one the killer was not
named. The window is still right for lava somebody was knocked into, and still decides that.

`Hazard` says what counts, read off the damage **type**, never the damage cause: landing an ender
pearl reports its cause as a fall. Hunger, poison, the border and `/kill` are not hazards.

Three things that look like simplifications and are not:

- **`HazardAttackDto` is not a `WeaponAttackDto`**, though it carries the item. Read as a weapon
  attack, a fall is reported as a melee killing, replayed with the attacker swinging at the landing
  spot, and laid at the scene as a melee weapon. Stored in the columns the table already had.
- **A hit that dealt nothing is written, as a miss.** A pull, a blast, a snowball: a
  `ProjectileAttackDto` with `wasHit` false, the shape `MissedShots` writes. It is never a share or a
  killing blow, and it is what lets self-defence see who started it. Without it the first record
  between a fisher and their victim was the victim hitting back on the way down.
  A swing that reached somebody and took nothing off them - a shield held up, Resistance - is
  written the same way, as a `WeaponAttackDto` with `wasHit` false. It is built with every other hit
  (`buildNonProjectileDamageDto`) and goes down the one path for a hit that dealt nothing
  (`recordHarmlessHit`), so it has the weapon a weapon plugin reported. Armour or Resistance that
  soaked a blow still lets it knock them back, so that one tells the hazard rule. A shield knocks
  the attacker back and leaves the blocker where they stood, so a blocked swing tells it nothing:
  lava they step into next is not the attacker's doing, and a knock somebody else dealt them just
  before still stands. An arrow a shield stopped tells it nothing either; a snowball carries no
  damage for a shield to stop, so it knocks a blocker as it does anybody. A blocked swing is not laid at the scene as the weapon either
  (`MurderCrimeSceneImp.swings`). Written nowhere, somebody who blocked a blow and then killed their
  attacker read as the one who struck first. A swing something cancelled never reached them and is
  written nowhere.
- **`HazardBlame` holds no attacks, and is told of each hit by `FightRecorder`** in the call
  that writes it to the fight. `HazardBlameListener` sees the pull and the blast, which are not
  damage, and hands them to the recorder to write. One recording path, still.

A wind charge's blast names only its thrower, and so does TNT they lit. `HazardBlameListener` takes
a blast for a wind charge only when that player's wind charge burst on the same tick.

The kill credit on the entity is set as the damage lands, to whoever the recorder wrote it against
(`DamageRecordListener.onEntityDamage` sets it from what `FightRecorder.recordHarm` returns, the
recorder's own answer for that harm, so no listener depends on the order another was registered in), so it covers a
hazard somebody was knocked into and harm somebody applied alike, and cannot say something the case
does not. The death reads the same answer to find a killer, which is what lets `CrimeScope` see a duel.

Two events on one tick often need each other: a hit says who dealt it and the death after it does
not, a splash says whose potion it was and the effect it applies does not. `ThisTick` holds what
the first noted for the second to ask, and nothing from an earlier tick.

Every rule above reads attack-list order as the order the hits were dealt. That is true
at recording time and a lie after a reload — rows come back in engine order, UUID keys
mean no order at all — so `MurderInvestigationDtoBuilder.buildFight` re-sorts by
timestamp, the one place every loaded fight passes through. A timestamp is a whole second and
most fights have several hits in one, so the time alone cannot say who struck first:
`Attack.dealtOrder` (V9) is each hit's place in its fight, the mapper returns a case's hits in
that order, and the sort keeps it inside a second. Rows from before V9 have no order. Production
had 10,326 of 14,593 cases with two or more hits in one second, and their order is not recoverable. A verdict recomputed on load
flipping against what the replay shows means that sort has been lost.

## Guns and missed shots

Guns come from WeaponMechanics, whose bullets are not entities: no `ProjectileLaunchEvent`,
no `ProjectileHitEvent`, and a damage event whose damager is the shooter. Without listening
to it a shooting records as a melee hit with an iron hoe. `WeaponMechanicsShotListener`
in `investigation.fight.firearms` is the **only** class allowed to import
`me.deecaad`, and it is constructed only inside `registerWeaponMechanics()`, for the same
reason `registerPlaceholders()` is a method of its own.

**There is one recording path.** The listener never records an attack; it stores a
`WeaponHit` in `PendingWeaponHits` and `FightRecorder` consumes it when `DamageRecordListener`
hands it the values of the Bukkit damage event on the same tick. Recording from a WeaponMechanics event as well
writes two attacks per bullet. A hit read on a later tick is stale and is discarded.

**A gun's death names no killer.** WeaponMechanics applies its damage by setting health, so the
death arrives as generic damage with no causing entity. `DeathInvestigationListener.killerOf` asks
the recorder for the hit it saw on that tick (`lastHitOn`). Without it `CrimeScope` never saw a duel
fought with guns, and the kill opened a case.

Their own grenade is the same death. A hit with the same player on both sides is written nowhere,
but the recorder still notes it as the last hit of the tick, so the death reads it as their own and
opens no case. Without that the death blamed whoever had hit them in the window before.

**A shot is whoever fired it, as it was fired** (`ShotMeta.attackerId`). Asked when it lands, an
archer who has logged out is nobody, and their arrow was written with no shooter, no bow and no
arrow. Who answers for it comes from the same place: the server first, and where it names nobody,
whoever answered as it was fired (`ShotMeta.answering`). Taken from the server alone, the arrow
named its archer and blamed nobody, so a kill by it opened no case. A shot somebody deflected is
the deflector's, shooter and answer both: the server makes them its owner and names them as the
cause, and `WhoAnswers` asks the server first. `ProjectileShots` forgets the shot as soon as
its owner changes, so every reader sees a shot never tracked: the archer's bow is not laid at the
scene against the deflector, and its flight back is no near miss of the archer's. A deflection is
told from a logout by the owner's id, which outlives the logout. A potion or a rocket keeps its shot until the tick after it lands: its damage comes after
the landing and reaches several players, and each reads what was thrown and from where.

**A hit is read at MONITOR** (`DamageRecordListener.onEntityDamageByEntity` for a player's hit and
`onEntityDamage` for damage nobody dealt, so a hit a protection plugin cancels at HIGH is not recorded). WeaponMechanics cancels a swing made with a gun in hand at HIGHEST. Read at NORMAL, each one was written as a melee hit that never landed.

**A miss is judged on where the bullet went, not where it stopped.** `ShotIntent` under
`investigation.intent` projects every player onto the segment from muzzle
to end and keeps those the path passed within the near-miss radius of, ahead of the muzzle,
before the end. Nothing is ray-traced: the end point WeaponMechanics reports is the
line-of-sight check. Arrows are judged the same way, one stretch of flight per tick. Each stretch
says how far the arrow had flown before it (`ShotSegment.flownBefore`), and answers only for what it
covers. Measured as a shot of its own, each tick's stretch had the muzzle's blind block again, so
misses were lost at random, anything slower than a block a tick could never miss, and a miss said
the arrow was fired from a block away.

**A shot that reached somebody was a miss at nobody else.** A shotgun's pellets and a multishot
crossbow's arrows are projectiles of their own, so a `ShotVolley` is everything one player fired on one
tick, and once any of it reaches somebody, a near miss of it at anybody else is not recorded. Judged a
pellet at a time, a blast that hit one player opened a fight with a bystander behind them, who then
read as the one attacked first (case B62E-4DE8). A pellet can end before the next of its blast is
fired, and one can hit ticks after another has passed somebody, so neither the listener nor the worker
can tell: `ShotIntentTicker` holds each near miss until nothing of its volley is flying, for at most
`VOLLEY_WAIT_TICKS`. An arrow that passes somebody and hits another within that wait is the same.

- **Somebody** is a player or a pet (`FightParticipants.sideOf`). A mob or an armour stand behind them
  excuses nothing, and neither does the shooter's own pet.
- **Reached, not hurt.** A hit whose damage is refused, by the kill limit or a region, is in no record,
  so a near miss at that same player still stands.
- **Waiting costs no order.** The recorder tells `ShotIntentTicker.beforeHit` of each hit before it is
  written (`JudgedHits`), and a miss of the player struck, past whoever struck them, is written first.
  Written after, whoever was shot at and answered read as the one who started it.
- **Who it passed and whether that was lawful are settled as it is found**, never after the wait: a duel
  can end in between.

**Nothing about a missed shot runs on the main thread except one tick task.** Event
handlers copy primitives into a `ShotSegment` and submit it to `ShotIntentPipeline`, whose
single worker thread applies the per-shooter cooldown before any geometry and judges
against a `PlayerSnapshot`. `ShotIntentTicker` is the main thread's whole share: drain
results into `MissedShots`, walk the arrows in flight, publish the next snapshot. The
worker never sees an entity. `ShotIntentLoadTest` is the shootout harness; if the main
thread's cost starts scaling with shots instead of players, it fails.

A shot is a `WeaponAttackDto` by type, since the attack types nest. `MurderCrimeSceneImp.swings`
leaves shots out, so a gun or a bow is never laid at the scene as the melee weapon.

A gun is told from a bow by `Firearms`, which reads the `weaponmechanics:weapon-title`
tag off the stored item bytes, so a case recorded with WeaponMechanics still reads as a
shooting after the plugin is removed. `AttackType.FIREARM` needs a driven clue
(`game-config/driven-clues/casing.yml`) or `MurderCrimeSceneImp.fallbackWeapon` throws.

## The clue search

A detective searches a case by clicking its body and pressing Start Search. The search buries each
item clue as a real block of suspicious sand, shown to every player as the block it replaced, and
the detective brushes them out with a vanilla brush.

- **One case has one search at a time.** `MurderClueCaptureMinigame.activeFor` finds it. The start
  screen (`ClueSearchInitMenu`) leaves out Start Search while one runs, says who is searching in red
  in its place (`search-running-status`, and `own-search-running-status` to the searcher), and
  asks again on click. With two searches of one case,
  each clue went to whichever search was asked first.
- **Only the searcher brushes.** `BrushableIntegrityListener` refuses every other player's
  right-click and every stroke they make, another detective on the case included, so the block stays
  and nothing drops. With no search of the case running, nobody brushes it. Anybody could brush a
  clue out and keep it, and the detective was told they had recovered it and was paid for it.
- **Nobody breaks a clue's block**, the searcher included. Dug up with a pickaxe, it was lost for
  the rest of the search. Falling, pistons and explosions are refused beside it.
- **A clue is found when it comes out.** `BrushCompletionListener` sees the block turn to sand on
  the last stroke, and on the next tick fires `ClueBrushEvent` (the pay and the BRUSHED row) and then
  `BrushableClueRevealEvent` (the search counts it). A stroke that only takes dust off fires nothing.
  Fired from the dust, a detective who let go halfway was paid for a clue still in the ground. The
  item that drops is the searcher's alone to pick up.
- **The clue's line comes before the end.** `collectClue` counts the clue, sends its line and
  then ends the search when it was the last. Ended first, "Recovered ..." came after "Every piece of
  evidence is secured.". A minigame that has ended paints nothing on the action bar
  (`AbstractMinigame.updateDisplay`), so a late announcement cannot put its clock back.
  `onEntityComplete`, which the api declares, is `collectClue` too: one way to complete a clue.
- **The pay is checked a tick later.** `BrushCompletionListener.found` publishes in the next tick, and
  only if that case's search still names the same searcher, running or paused: the last stroke was
  taken while it ran and the item has dropped. A timeout or a cancel in between takes the clue with
  it, so it pays nothing.
- **A restart finds nothing twice.** Every clue is a real item, and one stashed in a chest survives
  the cancel, so a search begun again that buried the clues once more would hand out fresh ones.
  `ClueSearchInitMenu.keptBy` reads the detective's progress sessions, of every claim of theirs, once
  (`BrushedClues.keptBy`): the item clues of the case they brushed out (the corpse does not count) and
  the clues they analysed. It is a future,
  and the search starts on the main thread when it answers; a failed one starts nothing, since read
  as "none" it would bury and pay every clue again. The new search counts those as found, takes
  their blocks back out of the world, and pays each to this claim's session, which pays a clue once:
  a restart of the same claim pays nothing more, and a new claim, whose progress started again, is
  paid for what it carried over, so the clues add up to the configured total. The corpse and those
  clues are paid together, in one write (`awardBrushClues`, `addClues`). Only the rest are placed.
  A search starts only when the detective carries every clue they already brushed out and have not
  analysed (an analysis uses the item up), in the inventory or the ender chest, a shulker box or a
  bundle of any colour there included, and whatever those hold in turn (`ClueSearchInitMenu.carriedClueIds`,
  `foundButNotCarried`); otherwise it is not started, and `clues-not-carried-status` names the clues
  to bring, so a case is never searched, and won, with the evidence out of reach.
  A search with every clue already brushed out says so (`all-found-line`) and ends won on the next
  tick. The cleanup of dropped clues looks in the scene's world, near the scene, and not in the
  detective's: as far past the scene's box as `clue-sweep-margin-blocks` says.
- **A clue whose item the world destroys is buried again.** `ClueItemLossListener` sees an item
  removed as `DESPAWN`, `DEATH` (burnt, blown up, killed) or `OUT_OF_WORLD`, and `LostClueItems`
  revokes the clue for the detective the item names: a clue item is stamped with whoever it came out
  of the ground for (`ClueItemMarks.stampBrushedBy`, as it drops, is handed over, or is given by
  `/hs admin investigation clues`, which names the staff member). Every clue item the plugin hands
  out names someone, so an item that names nobody is none of ours and is passed over. Every other cause leaves the item somewhere (a player or a hopper
  picked it up, its chunk unloaded, it went through a portal), and a clue taken for lost that is not
  would be a second copy. What the server never reports - a crash before the inventory was saved, a
  plugin that deletes items - stays found; the carried check above keeps such a case from being
  searched with no evidence. Staff clear it with `/hs admin investigation unbrush <case> <player>`
  (`CaseAdministration.clearBrushed`): the item clues that detective brushed out and has not analysed
  are taken back, points and all, and their next search buries them again. It is refused while a
  search of the case runs and once the search was won.
- **Whether a take-back from outside a search happens is `ClueTakeBacks`' to decide.** A lost item
  and `clearBrushed` both go through it, and only translate what it answers: `SEARCH_WON`,
  `SEARCH_RUNNING` or `TAKEN_BACK`. A search takes its own clues back through `revokeBrushClues`.
- **A won case takes nothing back** (`ClueTakeBacks`, `InvestigationAccessHelper.revokeBrushClues`, `isSearchWon`).
  Once searched, a case can never be searched again, so a take-back there only took points off, and a
  clue item that despawned after the win could lock a section the detective had opened.
- **A clue item destroyed while a search of its case runs is handed to that search**
  (`ClueTakeBacks.takeBack`, `MurderClueCaptureMinigame.clueItemLost`), not taken back at once. The search
  still counts the clue: its block is brushed out and cannot be found a second time, so taken back
  then, the progress and the search's count disagreed. A search that is lost or called off takes it
  back with what it takes back itself, so the next search buries it again; a search that is won keeps
  it, as a won case does.
- **What a cancel, a timeout or a forced loss takes back is buried again.** A clue whose item it takes out of the
  inventory or off the ground is no longer brushed for the detective the item names
  (`CluesTakenBack`): a co-detective's clue handed to the searcher is theirs.
  `InvestigationAccessHelper.revokeBrushClues` forgets them in every session that detective has on
  the case (`takeBackClues`), each session written once. Only their open session is debited: it takes
  back what each clue paid, with an award row per clue. An earlier claim's session loses the clue
  with no award row and no change of points, since what a closed claim paid is history. Saving the session deletes its BRUSHED row, so a reboot does not bring it back. So
  logging out mid-search and starting again buries it once more, and the detective never holds more
  of a case's clues than it has. A clue stashed elsewhere was never taken back, and stays brushed. A
  take-back creates no session.
- **A save never brings back a deleted session.** A session is stored once, as it is made; every
  later save of it, the one that closes it included, writes only while its row is stored
  (`saveSessionIfStored`, the check and the save in one write on `HomelandDatabase`'s single writer thread:
  the check takes no row lock, so the guarantee goes if the writer ever becomes a pool), with the award rows of what it paid
  in the same write and none for what pays nothing. Saves of one session wait for each other, so one queued behind a slow save
  reaches the writer after a delete of the case's progress asked later - a timeout that sends the
  case cold, a void - and writes nothing. `RecordPersistenceIT.aTakeBackWritesOnlyAStoredSession`
  and `InvestigationProgressManagerImpTest.aSaveQueuedBehindASlowOneDoesNotBringBackAWipedCase` hold
  it. The cost: a session whose first save failed is not stored by a later one.
- **Shutdown waits for the progress saves.** The searches are cancelled in `onDisable`, and each
  take-back is a save queued behind any save of its session still running, which reaches the writer
  only when that one ends: after `HomelandDatabase.close()` had stopped taking writes, it was refused.
  `onDisable` waits on `InvestigationProgressManagerImp.queuedSaves()`, the last save of every
  session, through `awaitOnShutdown` before it closes the database, so every save asked for before
  then reaches the writer, within the same ten seconds. `SaveQueue.all()` looks at the queue again
  when the saves it saw have ended, so a save that queues another while it waits is waited for too.
- **A paused search is not played.** `MurderClueCaptureMinigame.isPlayable` is the one rule: only a
  running search is played. `BrushableSearches.brusherOf` names nobody for a search that is not, so
  no stroke stands, no dust shows and the protection bypass gives no pass; and the search is won in
  one place, `completeWhenAllFound`, which asks it and is asked again on resume. A clue that lands
  while paused (brushed out on the tick of the pause, or handed over by the reachability check) is
  counted, and the search is won when it is resumed.
- **Pausing and resuming tell the detective** (`message-paused-by-staff`, `message-resumed`). Only
  `/hs admin minigame` pauses and resumes a search.

## Discord webhooks

`game-config/notification-config/discord-webhooks-config.yml` is organised **per webhook**: each
named entry has a URL and the list of events it receives, and the same event can be listed under
any number of webhooks. `DiscordWebhookConfig` inverts that into event → URLs at load, so a
`DiscordWebhookListener` handler pays one lookup for an event nobody listens for. The shipped
`webhooks:` is `{}` on purpose - a missing section is copied back from the jar on every load, so a
shipped example webhook would return every time an operator deleted it. The example lives in the
comment.

The event names are `WebhookEvent`, one per case status rather than one "status changed", so a
public channel can take `case-solved` without `case-open`. **Only `case-suspects-named` names a
suspect.** A webhook is usually a public channel; anything that would has to be its own event so a
channel only gets it by listing it. Most webhook events ride on a Bukkit event of the feature's
own (`jail.PlayerEscapedEvent`) fired through an `EventPublisher` at the point the thing happens
(escape, recapture, surrender, bail, custody, kill limit, payout, duel); the detective ones fire
from `InvestigationImp` itself, the way status changes do, so every path - claim, admin, inactivity
drop - is covered and a case loaded from the database, which fills the map directly, fires nothing.

A URL must be a Discord webhook. The one exception is a receiver on `127.0.0.1`, accepted only when
the server's JVM was started with `-Dhomelandsecurity.webhooks.allowLoopback=true`, which only the
live-server tests' server is: no file can switch it on, and `localhost` or any other host is still refused.

Handlers copy strings off the event and hand the rendered JSON to a `WebhookSender`;
`HttpWebhookSender` is the only thing that talks to Discord, from its own thread, honouring the
rate-limit headers and retrying a 429. Player-typed values go through `DiscordMarkdown.escape`
and every post carries an empty `allowed_mentions`, the Discord form of the unparsed-tag rule.

## Fines and debt

A wanted point is filed with a `WantedLevelChange`, built with `WantedLevelChange.of(actor, amount)` and
only what the caller has (`reason`, `investigation`, `metadata`, `sentenceMinutes`, `fineCents`,
`victim`, `judgedBy`) and handed to `CriminalRecord.recordWantedLevelChange`. The minutes, the fine,
the victim and the judgement are kept only when the change raises the level.

A charge carries a fine the way it carries time: `fineCents` on `WantedLevelHistory`, set by the
officer in the charge dialog, per point for a solved case, and by `fugitive-wanted-fine` for an escape.
It is **levied at jailing**, not at filing - `JailingManagerImp` reads
`WantedChargeLedger.outstandingEntries` *before* `recordJail`/`recordRecapture`, because recording
the jailing settles the charges and leaves nothing to add up. The fine is for the reasons of the fined
charges (`fineReason`), not the jailing's reason, which falls in only when none of them has one.
Treasury's ledger holds 255 characters, so `LedgerMessages.fit` cuts every message sent to it.
A charge with no fine costs nothing;
it is never priced at a rate, so nothing filed before fines existed is billed after the fact.

The money goes to the jail's government (the same flag that funds arrests, then
`default-fine-government`) through `FineCollectionService`, which is Treasury or nothing. Whatever the
balance cannot cover becomes a row in `FineDebt`, held in memory by `FineDebts` while unsettled.
Treasury is read-only to us and announces nothing when money arrives, so debts are collected by
asking: at the levy, on join, every `collection-interval-seconds` for online debtors, and on
`/debt pay`. A fine or a debt is `long` cents everywhere (`Cents`) and becomes `BigDecimal` only at
Treasury.

Bail and payouts are `double`, since no balance of them is kept or added up across transactions: each
is worked out, shown and paid once. A payout does add its parts (a base, a rate per clue and per
suspect) before it is rounded, which is why it is rounded only after. Each is worked out from a
rate, so it is rounded once, to the nearest cent, half up, where it is worked out: `Money.payable`,
in `BailServiceImp.calculateBail` and `PayoutsSettings`. That one number is shown and charged. A
configured maximum is rounded down (`Money.payableAtMost`) and the smaller taken, so a rounding never
exceeds it; a minimum, bail's floor, rounds up with the amount. `Money` is `Cents`' rounding read back
as a `double`. An amount above what a `long` of cents holds is not an amount: `Money.payable` throws for one, so whoever
charges or pays asks `Money.isTooLargeToHold` first and refuses with a warning (a bail is then not offered
and `payBail` answers `DISABLED`; a payout is `REFUSED`), and a forgotten check fails in a test instead of
charging 0. A payout's ceiling is applied before the amount rounds, so a too large amount with a ceiling
pays the ceiling. A line that only reads uses `Money.forDisplay`. The Vault services round at their
boundary, and every payout service rounds an amount before it writes it (`format`), so 6.8518635 reads
as 6.85. Bail is charged through `EconomyService` and so is written by `EconomyService.format`, the same
economy's own, never the payout service's (Treasury's, when both are installed): the dialog, the chat
replies, the paid notice and the event read the one number in one form, and the paid, insufficient-funds
and declined lines of the bail screen name the price at the click (`BailResult.amount`), not the one the
screen opened with. With no economy it is two places, no symbol and a thousands separator, always in
`Locale.ROOT` (`PayoutAmounts.plain`; the shared `CurrencyFormatter` follows the server's locale).
`bail-config.yml` has no symbol or decimals. A price that honestly works out to zero still charges nothing.
A bail priced above zero that rounds to nothing, or that is not a number, is refused as a too large one
is (`BailServiceImp.refusesAsUnpayable`): not offered, `payBail` answers `DISABLED`, and the warning
names the two keys to correct, once per session for each reason. Rounded to nothing, it would release
the prisoner for free. `/hs bail` then says bail is not available, not that there is no sentence.
A payout that rounds to nothing is `NOTHING_OWED` in both payout services, and `EconomyService.charge`
succeeds for an amount that rounds to nothing without asking the economy, so a caller refuses a price
it does not mean to be free.
Never turn a debt into a `double`: a retry has to send exactly the amount that was saved.

**Never twice.** A collection writes its amount to the row (`pendingAttemptCents`) and waits for
the save *before* transferring, under a key naming the debt and the attempt. A crash leaves the
amount there, and the retry sends exactly that amount under exactly that key - never a fresh one
worked out from the balance. A retry that still fails is left alone until a restart rather than
guessed at. All state in `FineDebts` changes on the main thread; Treasury results hop back first.

Erasing a case takes its fines with it (`CaseRecordErasure` works out the share, `CaseRecordEraser`
applies it): the share cancels what is unpaid first, and only what was over-collected is refunded, by
the government that received it, through `PayoutService`.

## Voiding

DHS voids a case or a charge instead of asking for a delete, and the owner reviews every void
(`/hs voided`). A void is **the eraser plus a kept case**: `RecordVoider` takes off the record exactly
what `CaseRecordEraser` takes off for a delete, but leaves the case's rows - fights, attacks, clues -
where they are, because they are the only evidence of whether a bug made the case. Before anything
is erased it writes a `RecordVoid` row with a snapshot of every charge the preview names
(`RecordVoidCharge`), since the eraser removes those charges from the record and nothing else
would remember them. A void whose erase fails stays `recordsErased = false` and is cleared again
from its detail dialog; that is safe because a second erase changes nothing.

- **A voided case costs the boot nothing.** Each murder-case mapper has one select, scoped by a
  `CaseScope`, and its `WHERE` is `LiveCases.IN_SCOPE`. The boot passes `CaseScope.live()`, which
  leaves out every case voided whole, in every module's query: filtering only the base query would
  still fetch each voided case's attacks and drop them. A charge void leaves its case loaded. No
  mapper writes the void filter itself.
- **`CaseScope.one(id)` and `loadOneDtoAsync` are for review and reinstate only.** The same select,
  for one case, voided or not: one query per module, never remembered as stored. The boot still loads
  by table.
- **One voider action runs at a time, whatever it is on.** Voiding, clearing records, reinstating and
  deleting share one busy flag in `RecordVoider`; a second is refused `IN_PROGRESS`. Voids are rare,
  and two on different targets can still touch the same records.
- **Every refusal and failure is one line in `messages.yml`**, under `voided.`, read through
  `VoidReplies` and shown at the top of the screen the player lands on, without the chat prefix. A
  screen's own yml keeps only what is its own, such as what a finished action took off. A stale click
  reports the refusal the voider would give.
- **One eraser.** `findCaseRecordEraser()` is the instance delete and void both use; the screens reach it through the voider.
- **A void's result is one of three.** `RecordVoider.Result` is sealed: `Cleared` (the records are off and
  the void is marked so), `NotCleared` (the eraser failed) and `NotMarked` (the eraser ran, marking the
  void failed). Callers `switch` over it. `RecordVoid.caseId()`, `reviewedAtEpochMs()` and `reviewedBy()`
  are `Optional`s, and a void with no review time is still one to review.
- **One readiness check: `findRecordVoider()`.** The voider is built only once the voids are loaded
  and the eraser, the jail and the database are up, so its being there means voiding is ready. Each
  way in asks it once - the Void Case and Void Charge buttons, and `VoidedListMenu.open`, which
  `/hs voided` and Admin Search go through - and hands the voider to every screen it opens. A screen
  reads voids, charges and previews through the voider, never the registry, the store or the eraser,
  so no handler checks readiness again. The admin commands use `findCaseRecordEraser()`, since a
  delete needs only the eraser.
- **The case screen asks one question before it changes the case: `mayChange`.** It is false for a
  case opened for review, and for a screen left open on a copy the manager no longer holds - voided,
  deleted, or replaced by a reinstate. Close, drop, void, the steps screen's track and its refresh
  all ask it, at build and on click. Never check the review flag button by button: that misses the
  stale screen.
- **The Voided list reads nothing from the database.** Each `RecordVoid` carries the players its
  charges were on (`criminals`), counted from the snapshot at boot, so the list reads them from
  `RecordVoids`. Only a void's detail screen reads its charges.
- **`unloadInvestigation` is not `removeInvestigation`.** Remove tombstones the case so no straggling
  save brings it back; a voided case must be able to come back, so unload does not.
  `CaseTeardown` is the one teardown delete and void share.
- **Mark Upheld ends a review.** `RecordVoid` holds `reviewedAtEpochMs` and
  `reviewedByUniqueIdentifier`, added by V8. A void with no review time is to review.
  `RecordVoider.uphold` sets both. Like reinstating, it waits for `recordsErased`. Only the reviewer
  whose update changed the row is answered with the void; a second is refused `ALREADY_UPHELD`.
- **The Voided list opens on the voids to review, oldest first** (`VoidShowing.OPENING`, which is
  `TO_REVIEW`, sorted by `VoidShowing.OLDEST_FIRST`). Its Showing option, `VoidShowing`, lists the upheld voids, those whose records are not cleared, or all
  of them. Home's Voided button counts the voids to review.
- **Reinstate deletes the void row first and re-files only if that delete removed it**, so two
  reviewers cannot file the same charges twice. Re-filed charges carry today's date, and the victim
  and the rule the snapshot kept for them (`RecordVoidCharge`, V9). They carry no note of the void:
  its row is deleted before they are filed, so the note pointed at nothing and showed players a raw
  id. A case whose status needed a scene comes back `COLD`. Reinstate and delete wait for
  `recordsErased`.
- **Remove Charge is gone.** Void Charge replaced it, and `homelandsecurity.wanted.remove` with it.
  `CriminalRecord.removeCharge` stays in `api/`, and old removal rows still read. A charge filed by
  hand shows the wanted entry screen's `none-text` as its case on the Void Charge screen.
- `charge-voided` names the player, so it is its own webhook event, like `case-suspects-named`.

## Auditing wanted points

A case does not store who it names: suspects are worked out from its hits on every load, so a
corrected rule reaches every case at the next restart. A wanted point already on a record does not
move. `/hs admin audit` brings the two back together, without anybody editing the database by hand.

- **`CaseAudit.judge` is the rule.** A point is held when the rule names its player and does not
  clear them as defending. A case the rule names nobody for, with nobody held, is voided whole;
  otherwise each point nobody is held to is voided on its own.
- **Each point is judged by the rule it was filed under.** The award writes the window, the share
  and whether defending others counted onto the point (`judged*` on `WantedLevelHistory`, V9;
  `ChargeJudgement`). A server tunes the rule, and a point filed under the old numbers is wrong only
  if the code, run again with those numbers, no longer charges it. A point that carries no rule is
  judged by the rule as it stands.
- **Only what is firm is found.** A case stored before `dealtOrder` has hits in one second with no
  order between them, so the case is judged five times: as loaded, with the deceased's own blows
  last in each second and first, and with each second's deaths first and last. An exchange begins
  after whichever of two players last died, so a blow in the second of its striker's own death can
  be of either life. Nobody is cleared on the way the database returned its rows.
- **Only the award's own points are judged again** (`system:case-solved`), and a case a person
  filed a point under is left alone whole. A reviewer who reinstates what the audit voided re-files
  under their own name; judged again, it would be voided again on every run.
- **A case from before 2.0.0 is read with the deaths just before it** (`SplitCases`). The jar of the
  time closed a fight at each death, so what decides such a case can be in the case before: the notice
  that told a bystander they could step in, or the opening blow of somebody whose burn killed the
  opener after they died. A point the case alone still holds is read again with its neighbours (each
  death no more than a rule's reach before its first hit, the longer of its window and its grace for
  every rule a point is judged by, and no later than its own, sharing a player with it, one level deep) and
  cleared on two checks, each held to whole seconds. A told bystander stepped in, where the point's rule
  counts defending somebody else: their first blow on
  the attacker landed after the defended's death and within the point's grace (a gap equal to it
  clears, as the live rule has it), or before the death,
  in the case before, with the fight going on into this one; they had not died since they were
  told, since a notice proves only the life it was told in; and they had struck the attacker in no
  exchange still going at that first blow, walked back across every neighbour to a lull longer than
  the window or the attacker's death before (their own death ends nothing, as in the live rule), since
  somebody already fighting the attacker is not stepping in. Or harm left behind: every blow of the
  charged player here landed after their own death at the hands of the deceased, who opened on them. It only clears, and only in the audit: loading a case is unchanged.
- **It cannot see what was never stored.** A case opened by a duel fought with guns, a creature's
  blow or a player's own grenade, before those were fixed, looks like a real one. Those are voided
  by hand from the case screen.
- **`CaseAuditor` runs it.** Finding reads every point filed under a case in one query, judges off
  the main thread and writes the report in the plugin's folder (`audit.report-file` in `config.yml`,
  `audit-report.tsv` as shipped); it changes nothing. It asks
  the voider's own preview about each point it would clear, and leaves out one that is already off
  the record, so the list is what applying it will void.
  `/hs admin audit apply` voids what was found through `RecordVoider`, one at a time, so each is in
  the Voided list to review and can be reinstated. It needs `void` as well as `admin.tools`, and a
  player, since a void records who made it.
- **`CaseAuditDumpIT` is the same audit over a copy of a database.** It runs only when
  `platform/paper-plugin/build/audit-db.properties` names one, and writes
  `platform/paper-plugin/build/audit-report.tsv`. Point it at a restored
  dump with every migration applied, never at production. The file names the zone the server runs in
  (`zone=UTC`), which it requires: a hit is stamped in that server's local time, and a step-in
  notice, stamped on the real clock, is read against the hits in it (`SplitCases`). The plugin's own
  audit reads them in the server's zone.

A hand-filed point's victim is `victimUniqueIdentifier` (V9). It was a name inside `metadata`,
which went stale on a rename; `VictimNoteConversion` gives each distinct name its account once, at
start, and the entry screen shows the victim's name as it is now through `victim-note-text`. The
name as it was filed is kept in `metadata` beside the account, without the old `Victim: ` label,
and shown when the account's name cannot be found: an account that has never joined this server has
none to look up. A point whose name no account owns keeps its old note, label and all. A
record read before the conversion is told as well (`PlayerRecordManagerImp.victimNamed`), so it
does not go on showing the name, or hand a void a point with no victim, until the next start.
`metadata` is no longer a note anybody composes: it holds that filed name and nothing else.

## Loops

No loop inside a loop. Give the inner one a method with a name, or a stream. Three levels in
`FineDebts.eraseShares` hid that each row was looked up a second time by a key the outer loop
already held. The same holds for the TypeScript under `platform/paper-plugin/src/test/e2e/`: flatten with `flatMap` and
`filter`, or a named function. `NestedLoopTest` holds the rule for every module's main and test Java sources, by parsing
them with the JDK's compiler, so a loop in a lambda inside a loop counts and a stream call does not. The rule is
lexical: a loop in a method that a loop calls is not nested (`ClassHierarchy.collectAll`), which is how the inner loops were given names.

## Imports

No wildcard imports and no static imports, in tests as in the plugin. A test writes
`Assertions.assertThat(...)`, `Mockito.mock(...)`, `Players.ALICE` and `Fights.fight(...)`, so the
call says where the name comes from. Checkstyle fails the build on either, and on an unused import.

Refer to types by their simple name and put the qualification in an `import`. A
fully-qualified name written inline — `java.util.List<String>`,
`@org.jetbrains.annotations.Nullable`, `new java.util.HashMap<>(...)` — is not allowed.
Checkstyle's `RegexpSinglelineJava` rule fails the build on one in code, an annotation's and a
`Mockito.mock(com.minecraftcitiesnetwork...X.class)` included; a name in a string literal or a comment
is not code. A line inside a text block is read as code, so a qualified name there is caught. A Javadoc reference imports its type too, and says `{@link BlockBreakEvent}`.

There are only two reasons to write one:

- **Selective classloading.** Referencing a soft-depend type (Nexo, Vault, EssentialsX)
  from a path that must stay loadable when that plugin is absent. An `import` alone is
  harmless, but a field or signature naming the type forces the class to resolve, so keep
  the reference inline and behind the feature gate. A lambda resolves the types it names when it is
  made, before the method it is handed to runs, so in a class every server builds every such
  reference, lambdas included, goes in a private static nested bridge touched only once the plugin
  is known to be enabled (`PermissionServiceImp.LuckPermsBridge`, `DirectionServiceImp.DirectionsBridge`).
- **A simple-name collision.** Two types in one file share a short name and only one can
  be imported.

Anything else — a type used once, a type only in a signature, reflection helpers —
gets an import. A name kept inline for one of the two reasons is suppressed for its file in
`config/checkstyle/suppressions.xml`, which the checker reads when it exists; there is none today.

## Dialog menus

Every screen is a `NavigableMenu` and builds its own Paper dialog, the way Realty's dialogs are built.
Confirmations are too. `DialogWiringTest` fails on a `MenuDialog` that is not one. The engine is under
the `dialog` package: `dialog.menu`, `dialog.nav` and `dialog.list`.

**A screen.** A screen implements `render(StatusLine status)` and passes `status` to
`MenuDialogs.screen`, which puts it first in the body. `build()` is `render(StatusLine.none())`, and
`StatusLine.none()` puts no line there: it is the status of a screen shown with none. A screen holds no
status of its own: the navigator holds the status line of the screen it shows and passes it in. A
screen also gives:

- `reopen()` - itself rebuilt from current state, keeping its page and query. Back calls it.
- `subject()` - what the screen above names on its Back button.
- `isConfirmation()` - true for a screen that only asks to confirm an action.

A screen reads `plugin.dialogStyle()` once at the top of `render` and passes that `DialogStyle`
to every `MenuDialogs` call. It keeps no `Supplier<DialogStyle>` field just to read it once.
A screen that has to ask for its contents each time it is shown again, as the steps screen, the
wanted board and the wanted list under it do, overrides `reload(player)` and returns `Optional.of(NavigableMenu.Reload.of(plugin, player,
pending))`: the load and how to build the screen from it. The default is empty. `reopen()` stays a plain copy. When Back, a
refresh or the end of an action puts such a screen on top again, the navigator puts the loading screen
in its place, so Back from the loading screen goes where Back from the screen would, and shows what the
load builds only while the loading screen is still on top. A failed load is logged once and shows the
screen as it was, under `load-failed-status`. No screen overrides `showTo` but `ConfirmScreen`, which draws for its viewer. A list whose contents are
in memory reads them again in `reopen()` instead: Outstanding Debts keeps its copy of the debts for
page turns and Apply, and reads `allOutstandingDebts()` again whenever it is shown again, so a paid or
forgiven debt leaves it; its `reload` only looks up the names of debtors and governments new to the
list. A name nobody has is kept as a miss (`NameLookups.Found.keptAs`), so it is not asked for again on
every Back. The wanted board reads the
wanted table once a run; after that the record cache answers.

**The permission gate.** `NavigableMenu.permitted(player)` is public and true by default. A screen
whose buttons all need one permission overrides it, as `AdminToolsMenu` does with `ADMIN_TOOLS`, and
as the charge form (`WANTED_CREATE`), the incoming duel (`DUEL`) and Surrender (`JAIL_SURRENDER`) do.
The jail list and the jailing form ask `Jailers.mayJail`: `police.jail` or `admin.tools`. Every way in
asks the same - the processing room's right-click, a suspect's arrival, the custody hand-off - and the
staff routes (`/hs admin jail`, Send to Jail) need `admin.tools` and `admin.jail`. The
answer to a lost permission is always the same: nothing runs and the dialog closes. No screen has its
own no-permission line. It is asked in three places, and no handler asks it again:

- **When a screen is placed or shown again.** `MenuNavigator.openRoot`, `open` and `replace` ask the
  screen's `permitted` first, and so do `show`'s landing and every fallback that places through them.
  `back` and `refresh` ask it of the screen they put back on top, whether or not it reloads. A screen
  the player may not see is not shown, the trail is forgotten and the dialog closes. The end of an
  action is the one exception: `complete` and `completeOnto` pass over every screen on the trail the
  player may not see, and a fallback they may not see is not opened, so the result line lands on the
  nearest screen they may see and the dialog closes only when the trail holds none. A screen passed
  over is not rebuilt. So a button that opens a screen with a `permitted` checks no permission on
  click; its build check (leave it out) stays. A player's file is `record.criminal.other`, a criminal
  record is `CriminalRecordMenu.mayRead` (their own with `record.criminal.self`, anyone's with
  `.other`), and no way into either asks again. Staff read somebody else's record through their file:
  `PlayerFileMenu.opensFileOf` and `fileOrRecord` decide it for `/hs record`, a Most Wanted row and the
  charge form's landing, and their own record stays the record. The screens that show part of a record
  ask the record's rule as well, through `CriminalRecordMenu.mayRead(player, record)`: wanted points
  and a wanted entry, jail history and a jailing, and the audit (with `audit`). A police record is
  `PoliceRecordMenu.mayRead`, with the police nodes. A record's case list takes the gate of the record
  it lists from its opener. Bail is `/hs bail`'s rule: your own with `jail.bail.self` or `jail.bail`,
  anyone else's with `jail.bail`. Each of these self-or-other rules is one `SelfOrOther`
  (`CriminalRecordMenu.READ`, `PoliceRecordMenu.READ`, `BailMenu.MAY_PAY`), which the screen and its
  command both read.
- **On every button of a screen.** A screen passes itself to `MenuDialogs.screen(this, ...)`, and
  every button but the exit is gated by its `permitted`: rows, page turns, Apply and the buttons above
  and below a list too.
- **On one button that needs a node of its own.** `MenuDialogs.button(style, role, label, tooltip,
  viewer, may, handler)` takes a `Predicate<? super Player>`, such as
  `HomelandSecurityPermission.AUDIT::has`. The button is `MenuButton.none()` for a viewer who fails it, and a
  click from a player who fails it by then closes the dialog. Use it for any button whose node the
  screen's `permitted` does not cover, as the player file's actions and the audit buttons do, so the
  build check and the click check are one statement.

Every way into a screen that overrides `permitted` must need at least what it needs. A command whose
requirement is wider says why in chat instead, before it opens anything, as `/debt` does for a
player who may see only others' fines; otherwise the screen silently opens nothing. A handler still
checks state that can go stale, such as a case that has left play.

**The trail.** A command opens a screen with `MenuNavigator.openRoot`; a screen opens the next with
`MenuNavigator.open`. Back is the trail's to answer, so no screen names its parent. Each of these
takes an optional `StatusLine`. `MenuNavigator.replace` swaps the screen for another view of itself -
the next page, a new find, a form shown again - without deepening the trail.

**Opening a screen that has to load.** `MenuNavigator.show(plugin, player, placement, data, build)` is
the one way. `data` is a `CompletableFuture`. `build` runs on the main thread once `data` is in, so a
screen's constructor may read Bukkit state, and it returns an `Opening`:

- `Opening.screen(menu)` - open `menu`.
- `Opening.screen(menu, status)` - open `menu` with `status` at the top.
- `Opening.refused(status)` - open nothing, and show `status` on the screen the player asked from.
- `Opening.notPermitted()` - open nothing, as for a screen the player may not see: the dialog closes, or a
  landing goes on down the trail. For a load that would change something, so that it is not started for a
  viewer the screen would refuse: `PlayerFileMenu.load` gives it before reading, since reading creates and
  saves a record for a player who has none.
- `Opening.then(pending)` - what loaded leads to another load, such as a typed name found whose file
  is still to be read. The player stays on the same loading screen until `pending` is in, and its
  opening lands where the first was to.

`Placement` is `ROOT`, `ON_TOP` or `REPLACE`, so a screen has one opener and the caller picks where it
goes. A future that is already complete opens at once. Otherwise the loading screen (`LoadingScreen`,
with the style's `loading-title` and `loading-text`) goes up on top of the screen the player is on, or
as a new root for `ROOT`. If the player has left the loading screen by then, the result is dropped.

A refusal, a load that fails, a `build` that throws and a `build` that gives no opening all land in one place: on the
screen the player asked from, with the line at the top. With nothing under it, or for `ROOT`, the loading
screen shows the line alone. A failure is logged and its line is the style's `load-failed-status`.
Nothing goes to chat. No caller writes `thenApply` or `thenApplyAsync` to build a screen.

A load handed out as a value is a `Pending<T>(data, build)`, and `show(plugin, player, placement,
pending)` opens it. A screen that is also a fallback for a landing gives a `load` method that returns
one, as `CaseBoardMenu.load` and `PlayerFileMenu.load` do. `Pending.now(menu)` is a screen already
built.

**Each screen's `open` resolves its own readiness.** A manager built late is found through a `find*()`
method on `HomelandSecurity` that returns an `Optional`, such as `findFineDebts()` or
`findJailingManager()`. The screen's `open` asks for it once, before anything else. When it is absent,
`open` calls `MenuNavigator.notReady(plugin, player, placement)` and returns, as `MyDebtsMenu.open`
does. When it is present, `open` hands it to the screen, so the screen and its handlers never ask
again. No caller checks readiness first, so a command, Home and a link from another screen all get the
same answer. A screen never catches `IllegalStateException` from a `getX()`. A button that should not
be offered yet is left out until the `find*()` is present, and the handler checks again.

`notReady` is `MenuNavigator.refuse(plugin, player, placement, StatusLine.error(style.notReadyStatus()))`.
Use `refuse` for any other refusal that has nothing to load, such as Pay All with nothing owed. It
lands where `show` puts a refusal: on the screen the player asked from, or alone with Close for `ROOT`
or with nothing under it. No caller passes an already-complete future to `show` just to refuse. A
screen that is ready and already built opens with `show(plugin, player, placement, Pending.now(menu))`.

`MenuNavigator.onMain(plugin, player, task)` gets other work back to the main thread: a save that then
completes, a lookup that then refuses a form. It runs at once on the main thread and on the next tick
from any other, and drops the task when the player is offline or the plugin is disabled. It never
builds a screen; that is `show`'s `build`. Inside a confirmation's `act`, use `mainThread(player)`
instead (see Confirmations).

**Results stay on screen.** After an action, `MenuNavigator.complete(player, status)` drops every
confirmation on top of the trail and shows the screen under them with the `StatusLine` first:
`StatusLine.ok` in the success colour, `StatusLine.error` in the error colour, and `StatusLine.warn`
in the waiting amber with a `!`, for an action that succeeded but leaves the player something to know,
as the charge form's fine filed while fines are off. It closes the dialog when nothing is left. Only an action that puts the player in the world closes the dialog: the crime
scene, a replay, an escort, a duel.

The end of `MenuNavigator.act`, which every confirmation's action goes through, never closes the
dialog on a result. When nothing is left on the trail to land on, as for a confirmation opened as a
root, it shows the screen acted from again as the root, rebuilt, under the line. It closes only when
the player may no longer see that screen either.

**An action's loading screen cannot be left.** While an action runs, a loading screen stands in place
of the screen it came from (`MenuNavigator.waitingScreen`, drawn by `MenuDialogs.waiting`). It has no
exit, and Escape does nothing, so a confirmed action's result always lands on the player: an officer
never files a charge twice because the first one looked lost. Its only button is the client's own,
which hides the window and leaves the trail as it is, so the result still lands. Nobody is stuck: every
slow action ends on work that finishes or fails (the database's executor, the Treasury worker, a Vault
charge on the main thread, a config reload, a name lookup bounded by `Delays.within`), and the hide
button lets the player go even if one hung. An action decided at once puts none up. The result lands
only while the player is still on that loading screen or, for one decided at once, that screen -
`isShowing`, the check a load and a reload make. A player who went offline or had another screen
opened meanwhile is shown nothing: the action has still happened, a failure is still logged, and an
outcome is logged at info as not shown, never sent to chat. `Outcome.inWorld()` with the loading screen
still up closes the dialog. The loading screen `show` and a reload put up keeps its Back.

A confirmation leaves out a button that can no longer act by overriding
`ConfirmScreen.canAct(viewer)`, and says why with `whyNot(viewer)`, a red line in the button's place
that the screen shows even on its first build (once, when a refusal's line already says it). Claim
asks `CaseClaim.refusal`, the checks the click makes, in its order: the case gone or taken, a viewer
who is not a detective, one already on the case, its victim or one of its suspects, or one at their case limit; the line is the refusal's own
message key. The incoming duel's Accept goes once the challenge has gone or the challenger is offline
(its exit then reads Close, not Decline). Surrender's goes once the player has left the room or can no
longer turn themselves in, the two refusals its click gives. A confirmation is drawn for its viewer:
`ConfirmScreen` shows through `showTo`. Its `render(status)` draws it for nobody in particular, with the
button offered; the click still checks. `exit(style, offered)` is told whether the button is there.

`MenuNavigator.completeOnto(player, status, match)` lands on the nearest screen on the trail that
`match` accepts instead. `match` is a `Predicate<? super NavigableMenu>`, such as
`CaseAdminMenu.class::isInstance`. `status` may be `StatusLine.none()`, to go back to the screen with no
line. When
nothing matches, it shows the screen under the confirmations. A screen the player may not see never
matches and is never landed on: the landing goes on down the trail to the first one they may.

`completeOnto(plugin, player, status, match, fallbackAt, ifAbsent)` opens `ifAbsent`, a
`Supplier` of a `Pending`, through `show` when nothing matches. `fallbackAt` says where:

- `ROOT` is a stand-in parent. Leaving a case lands by `CaseScreens.afterLeaving` (below), which
  opens a fresh case board as the root when nothing on the trail fits, as for a case opened by
  command. The trail stays under the fallback's loading
  screen until the fallback is placed, so a fallback that is refused, fails, or is one the player may
  not see lands on the trail as a landing does.
- `ON_TOP` opens it over the screen the player is on. A debt's Open File goes back to the debtor's
  file when it is on the trail (`PlayerFileMenu.isFileOf`), and otherwise opens the file on top.

A caller that knows the player may not see the fallback calls `completeOnto(player, status, match)`,
the form with no fallback, so nothing is loaded only to be thrown away: `afterLeaving` asks `CaseBoardMenu.mayOpen`, Open File
`PlayerFileMenu.mayOpen`. Deleting, solving and dropping a case all land by `CaseScreens.afterLeaving`
(solve through `CaseScreens.leaveCase`; delete and drop call it from their confirmation's `act`), which reads the trail with `MenuNavigator.onTrail`.
That passes over a confirmation and the loading screen (`NavigableMenu.isStandIn`), since a delete asks
while its loading screen is up and the confirmation is put back before the result lands:
the case board when it is there, else the nearest screen that is not a `SingleCaseScreen` of that case
(the admin search results, a player file's cases, the audit), else a fresh board for a player who may
see one, else the trail. A screen about one case implements `SingleCaseScreen`, so no landing after
leaving a case shows it again, and a staff trail is kept.

**Confirmations** extend `ConfirmScreen`, built with `super(plugin)`; the style is
`plugin.dialogStyle()`. The subclass gives the area, the subject, the details, the button's role
and label, and `act(player, response)`, which returns a future of an `Outcome`. The base draws the one
action button with Cancel in the exit slot. The button is gated by `permitted`, like every screen's,
and runs `act` through `MenuNavigator.act` (see Actions), which lands as the `Outcome` says:

- `Outcome.done(status)` - `complete(player, status)`, or the confirmation shown again, rebuilt, under
  `status` when nothing is under it.
- `Outcome.onto(status, match)` - `completeOnto(player, status, match)`.
- `Outcome.onto(status, match, ifAbsent)` - the same, opening `ifAbsent` as the root when nothing
  matches.
- `Outcome.next(status, next)` - drop the confirmations, then open `next` on top of the screen under
  them, with `status` at the top. `next` is a `Supplier` of a `Pending`, called on the main thread, so
  the load starts there. Back returns to the screen under the confirmation. Claiming a case uses it:
  the case opens once it is yours.
- `Outcome.refused(status)` - the screen acted from shown again with the red line, having done
  nothing.
- `Outcome.inWorld()` - the action has put the player in the world, such as a teleport, or has handed
  them to something that is not on the trail: nothing is shown and nothing is logged as not shown, and
  a loading screen still up is closed.

Build no `Outcome` with `new`; use these six. `outcome.now()` is the outcome as `act`'s result, for
an action decided without waiting.

`act`'s future may complete off the main thread. To go on from a result there, write
`future.thenApplyAsync(result -> ..., mainThread(player))`. `mainThread(player)` is the base's
executor for the main thread, and it drops the task when the player has gone offline. A screen that
is not a confirmation uses `MenuNavigator.mainThread(plugin, player)`, which it delegates to. Never
write `task -> MenuNavigator.onMain(...)` by hand.

An action that fails is an `Outcome` too, never a chat line. A claim that is refused is
`Outcome.done` with the reason, so it shows on the list the claim was opened from, rebuilt, since no
refusal can change by clicking again: `CaseClaim.attempt` returns a `CaseClaim.Result`, either
`Claimed` or `Refused` with a message key, and `ClaimCaseConfirmMenu` maps it. With nothing under the
confirmation - a body's claim, or `/hs investigation open <case>` - the confirmation itself shows again
under the reason, without Claim, since `canAct` asks the same checks. The corpse path claims with `ClaimCaseConfirmMenu.forCase(plugin, investigation, afterClaim)`,
whose callback has the player once the case is theirs (it offers the clue search on the next tick), so the
claim ends in `Outcome.inWorld()` and the dialog closes. The wanted form completes its outcome from the save,
so a failed save shows on the form in red, not as a chat line after a green "filed". A message key
shown on screen is read with `Messages.withoutPrefix`, since a status line carries no chat prefix.

Each gate has one place:

- A permission that went while the screen sat open is `permitted`'s. It closes the dialog.
- State that went stale (the case left play, nothing is owed, the void was reinstated) is an
  `Outcome` from `act`. A shared check returns `Optional<Outcome>`, as `CaseAdminMenu.stale` and
  `VoidReview.stale` do, and `act` returns it with `.now()`.
- `act` returns `Outcome.inWorld()` only when the action has put the player in the world or handed
  them to something off the trail: a jailing, a surrender, a duel, a guide, a claim's `afterClaim`. It
  never navigates itself.
- A jailing or a surrender the jail refuses has moved nobody, so it is `Outcome.refused`: the form, or
  Surrender, shows again with its own failed line and then the jail's reason, in the words the jail
  says in chat (`JailRefusals.line`): `messages.yml` lines read with `Messages.withoutPrefix`, and for a
  player already serving the `already-jailed-minimessage` template of the jail notifications, through
  `JailNotificationSettings.alreadyJailedLine`, so it is the same text. The jail still says it in chat
  as well. `PlayerOffline` is the one refusal with nothing more to say, and no jailing answers it today.
  `JailRefusalsTest` holds every kind.

The body states what will happen. A confirmation with a box to type in adds it through
`inputs(style)`; `ReasonConfirmMenu` is the one for a reason.

**Actions.** `MenuNavigator.act(plugin, player, screen, action)` finishes an action from any button,
not only a confirmation's. `action` is a `Supplier` of a `CompletableFuture<Outcome>`. It runs at once
on the main thread, and its future may complete on any thread, so build only text in it. The outcome
lands on the main thread while the player is online and still on the screen or its loading screen,
the way a confirmation's does, and
`Outcome.refused` shows `screen.reopen()` with the line. An action that throws or fails is logged
once and lands with the style's `action-failed-status`. No screen has its own failure line. A refusal
the action expects is an `Outcome` made inside the future: Mark Upheld on the void screen maps a
`VoidRefusedException` to an `Outcome` and rethrows anything else. Bail's Pay, Admin Tools' Reload and
the Scanners screen's Add Here use it too.

**Lists** extend `ListScreen<T>`. It holds a `ListView` - the find text, the choice in each
`ListOption`, and the page - and draws what every list shares: the count line, the empty and
no-match lines, the page line, the find box, the options, the go-to-page box, Apply, and Previous and
Next. The subclass gives `items()`, `row(item)` as a `ListRow`, `at(view)` for itself at another view,
the empty line and its own text. A list with no find label and no options is a plain paged list: no
inputs, no Apply, only Previous and Next. Every page turn and Apply goes through `showAt`, which
replaces the screen. A list that needs a permission overrides `permitted(player)`, like any screen,
and a row's handler never checks it again. A row still checks for stale state, such as a debt paid
since the list opened. A list that needs names it does not have yet for the next view overrides
`showAt` and calls `replaceAfterLookup(plugin, player, next, unresolved, learn)`. With nothing
unresolved it replaces the screen at once. Otherwise it looks the names up off the main thread under
the loading screen, then runs `learn` on the main thread with a name for every id that was answered. A
player nobody knows comes as `PlayerNames.unknownName()`, so keeping it means it is not asked again; a
player whose lookup failed or ran past the deadline is left out, so the next look asks again.
`OutstandingDebtsMenu`, `VoidedListMenu`, `WantedListMenu` and `CaseSectionMenu` use it. Each looks up
only the page it shows, except while a find is typed. The Closed list's find looks up the names of the
cases its period and result keep (`ListQuery.kept`), not of every closed case. A `showAt` override always ends
in `replaceAfterLookup`, never in `next.shown()` or a bare `MenuNavigator.replace`: a typed page is
checked there, after `learn`, so it is counted against the list with every name in. Nothing caches
text built from a name not looked up yet: `CaseBoardContents.searchText` keeps a case's find text only
once every name in it is known. A board refreshed for Back keeps only the names: the Closed filters
read each case's death and status as they stand (`ClosedCasesQuery.of`), and the find texts are
built again, since a case's status and detectives change. A viewer who sees only their own cases has
the board read off the detective index, not every case. A section or find list rebuilds over the same
contents for a page turn or a find, and over `contents.refreshed` for `reopen()`, so a case that has
left the board since is gone from it. A click on such a row shows the list again with the case board's
`gone-status-minimessage` in red.

A list filters what it already holds in memory, on the main thread, through `ListQuery`: the filters
first, then the find text, the order and the page. `apply` gives a `ListPage`. A filter is a
`Predicate<T>`. `ListQuery.matches(find, text)` is the one find rule: stripped, ignoring case, and a
blank find matches everything. Code that finds outside `apply`, such as `OutstandingDebtsQuery`, calls
it rather than writing its own. A list whose items are already in order uses `ListQuery.keepOrder()`,
and then nothing is sorted. Code that only needs a page, not a screen, uses `ListPage.of`. A list opens
on a useful slice (`ListView.choosing`) and says how many items match. The page line shows only when
there is more than one page. An empty list says so in the body; it is not a button. A typed page that
is not a page of the new list shows the list again with `bad-page-status` in red, once the names the
new view needs are in.

**The layout.** `MenuDialogs.screen(menu, style, title, status, body, inputs, buttons, exit)` makes
every dialog. `menu` is the screen itself, `this`, and its `permitted` gates the buttons. The buttons
go in one column, in the order given, each at the style's button width. `exit` goes in the exit slot,
and Escape runs its handler too. With no buttons the dialog is a notice whose one button is `exit`.
The one dialog it does not make is `MenuDialogs.waiting(title, body)`, an action's loading
screen, which has no exit and cannot be closed with Escape. Nothing else makes a dialog;
`DialogWiringTest` fails on any other class that does. `MenuButton.none()`, `MenuDialogs.noLine()` and
`MenuDialogs.noInput()` in the buttons, the body or the inputs are left out, there and nowhere else, so
none is ever drawn, clicked or counted. A body line is `MenuDialogs.text(style, component)`, and a typed
value is read with `MenuDialogs.typed(response, key, maxLength)`.

- **The exit slot** holds Back, Cancel or Close, never a grid button. `MenuDialogs.backExit(style,
  viewer)` is Back, named after the screen under it (`« Back to Suspects`), or Close on a root.
  `backExit(style, viewer, parent)` reads `« Back to <parent>` on a screen opened by a command, and
  opens `parent` as a new root. `MenuDialogs.cancelExit(style)` is a confirmation's Cancel. A screen
  carries its own exit label only where it truly differs, as Surrender's "Not yet" does.
- **The title** is `Breadcrumb.title(style, area, subject)`: the area in bold server blue, then `»`,
  then the subject. A screen about a case or a player names it in the area: `CASE F524-367B »
  Suspects`, `PLAYER Steve » Debts`.
- **Buttons are made only by `MenuDialogs.button(style, role, label, tooltip, handler)`**, the same
  without `tooltip` for a button with none, or the overloads with `viewer, may` before the handler for
  a button gated on a node of its own (see The permission gate). The handler is attached to the button,
  so it can never be left without one. It is a `ClickHandler`, given the `Player` who clicked and the
  response. A button that does not apply is `MenuButton.none()`, which holds
  nothing to draw or click. The `ButtonRole` sets the label's colour, never the label:

  | Role | Use |
  |---|---|
  | `OPEN` | opens another screen |
  | `ACTION` | the screen's main action |
  | `SETTING` | changes a setting |
  | `IRREVERSIBLE` | an action that cannot be undone |
  | `EXIT` | Back, Cancel or Close, through the exit helpers |
  | `PAGING` | the previous or next page |
  | `ROW` | a list row, whose label is coloured part by part |

  The buttons go in this order: screens to open, then actions, then settings, then irreversible
  actions. Paging goes after the list rows.
- **`dialog-style.yml`** holds what every dialog shares: the button and body widths, the list page
  size, the Close, Cancel and Back labels, the paging text (`previous-page-label`, `next-page-label`,
  `apply-label`, `page-info`, `page-input-label`, `bad-page-status`), the loading screen
  (`loading-title`, `loading-text`), the shared status lines (`load-failed-status`,
  `action-failed-status`, `not-ready-status`) and the colours. No menu's own yml carries any of
  these. Button and status colours are **saturated, never pastel**: pastels and greys wash out on the
  grey stone button texture. The title's area name is the server's blue, `#00AAFF` (`open-colour`).
  A button that opens a screen is plain white, as vanilla's are (`screen-button-colour`); a main
  action is bold green, a setting yellow, a can't-undo action bold red, and Back, Cancel and Close
  bold red (`exit-button-colour`). What waits on the player, such as Home's "17 waiting" on the case
  board, is bold amber (`waiting-colour`), shown only while the count is above zero. Body text keeps
  its label, value and key colours, and status lines their success and error colours. A warning line
  (`StatusLine.warn`) shares `waiting-colour` on purpose: it is not a fourth colour with a key of its
  own. A changed
  default ships under a new key, since a server keeps the value its file already has. Each
  `StyleColour` carries its yml key and shipped hex. It is
  `DialogStyle`, read through `Supplier<DialogStyle>` (`plugin::dialogStyle`), since `/hs reload`
  swaps it. A label in a menu's own yml carries no colour tags and no width, since the role and the
  style supply them. A label whose text changes ships under a new key.

**Screen text.** A screen's yml maps onto an `XSettings` record that implements `ScreenSettings`, so
it has `title-area` and `title-subject`. The screen reads it through `new ScreenText<>(settings,
placeholders)`: `text(template)` renders one template with the placeholders bound unparsed,
`text(template, extra)` binds more values for one line, and `area()` and `title()` render the title
pair. A screen's `subject()` returns `title()`. A line that binds a component, such as a status in
its own colour, uses `text(template, extra, tags)`, so no subclass keeps a copy of the placeholder map.
A config class exists only where it has real logic, such as a switch over a status, and then it
extends `ScreenText`. A getter that only wraps one template does not exist: write
`text.text(text.settings().x())` at the call. A title read for Back labels binds only cheap values.

**Shared text.** Text that several screens show the same way comes from one place:

- `DebtPlaceholders.of(debt, payouts)` gives `%left%`, `%fine%`, `%paid%` and `%date%` for a debt.
  `DebtDetailMenu`, `MyDebtsMenu`, `OutstandingDebtsMenu` and `PlayerDebtsMenu` use it and add their
  own keys.
- `game-config/menu-config/investigation/void-headings.yml` (`VoidHeadingSettings`, read through
  `plugin.voidHeadingConfig()`) holds the kind of a void and the filed-by-hand text. The Voided
  list, the void review screen and the Reinstate confirmation use it. Reinstate words the kind itself,
  in its own yml.
- `Actors.identifier(sender)` is how a staff member or the console is written into the audit trail:
  the player's account as a UUID, so a rename cannot make the stored name stale, or `admin:console`.
  The plugin's own actors are `PlayerNames.SYSTEM_ACTOR_PREFIX` and a word. `displayActor` still reads
  the older `player:<name>`. Every screen, command and service that records who acted calls
  it. Do not write another copy. That is the audit trail's wording, never shown: a screen shows a
  stored actor through `PlayerNames.displayActor`, which gives the name, `display.console-name` for
  the console and `display.system-name` for what the plugin did by itself (`system:case-solved`).
- `CriminalRecordPlaceholders.owedBy(plugin, playerId)` is what a player owes, in cents, and 0 when fines are
  not running. `HomeMenu`, `MyStatusMenu`, `PlayerFileMenu`, `PlayerActionConfirmMenu` and
  `CriminalRecordPlaceholders` use it.
- `VoidOutcomes.of(result, failure, landOn, done)` is where a void or a clear of its records lands:
  the failure's `VoidReplies` line, that the records were not cleared, or `done`'s line for what the
  eraser took off. `VoidCaseConfirmMenu`, `VoidChargeConfirmMenu` and the void screen's Clear Records
  use it.
- `CaseRecordEraser.KeptJailingRow.placeholders()` is a kept jailing as a template reads it:
  `%player_name%`, `%jailed_at%` and `%minutes%`. Void Charge and Delete Charge read it, and
  `CaseRecordEraser.Preview.keptJailingLines(line)` gives Void Case and Delete Case their lines from
  it, with `%date%` as well, the name their ymls ship with. Each renders with a line in its own yml: no
  screen reads another's.
  `CaseRecordEraser.isOnRecord(record, chargeUuid)` is whether a charge is still there to take off;
  the wanted point screen, Void Charge and Delete Charge ask it.
- `Failures.unwrap(failure)` is the failure a future's wrapping hides, and `Failures.messageOf` its
  message for an `<error>` placeholder. The navigator, the voider, every screen and every command read
  a failure through them; none prints `getMessage()`.
- An action that lands on a screen of one class with a green or red line is
  `Outcome.ok(line, Screen.class)` or `Outcome.error(line, Screen.class)`, as the player file's staff
  actions land with `PlayerFileMenu.class`; `PlayerFileMenu.notReady` is the style's not-ready line
  there. `PlayerActionConfirmMenu` and `AdjustSentenceMenu` use them. The reason a staff action
  records when none is typed is in `StaffReasons`, read by those screens and by the admin commands
  they mirror.
- `WantedEntryPlaceholders` reads a null setting as blank once, so every screen that describes a
  charge gets clean values.

**Shared screens.** Some actions exist once and every screen that offers them opens the same one:

- Track and Stop tracking are `PlayerActionConfirmMenu`, with `Kind.TRACK` or `Kind.STOP_TRACK`.
  `PlayerActionConfirmMenu.trackKind(plugin, officer, playerId)` says which one the officer gets. The
  player file and the wanted history screen both open it.
- Emergency Calls opens only through `EmergencyCallsMenu.open(viewer, plugin, placement)`. Home keeps
  no copy of the reports: its count reads them each time it renders.

**Names.** `NameLookups.players(plugin, ids)` looks up many players' names and completes with a map;
`NameLookups.all(plugin, keys, lookup)` does the same for any key, such as governments. The lookups
start on a virtual thread of their own, never the caller's, so the main thread never waits on a
profile read. Each key has `NameLookups.DEADLINE` (5 seconds), waited on through the database's
`Delays.within`, so one slow name cannot hold the loading screen. The
future may complete on any thread, so a screen hops back with `MenuNavigator.onMain`, or opens
through `show`, before it shows anything. A lookup never fails: a name it cannot find is left out,
and the screen shows it with `PlayerNames.displayName(id, names)`. A government's name is
`FineCollectionService.displayName`: empty for a government Treasury has no account or no name for, and
while Treasury is not installed or not registered yet, so a screen kept open asks nothing again and
shows no Loading on every Back; a screen opened later asks afresh. A failed future only when Treasury is
there and fails to read it, an outage, which `TreasuryFineCollection` warns about once per government
until it next reads, and which is left out and asked again, never kept as an unnamed government. A screen that keeps names
for good uses `NameLookups.lookUpPlayers(plugin, ids)`, which asks `AccountLookups`, whose `Found` tells nobody
by that id (`missing`) from a lookup that failed or ran out of time (in neither), and keeps
`found.keptAs(PlayerNames.unknownName())`. Look up only the ids not
known yet and keep the rest across page turns. `NameLookups.actors(plugin, identifiers)` is the
same for stored actor identifiers, such as who filed a charge. Its map is keyed by the identifier as
stored. An identifier that is not a UUID, such as the console, is left out and shown as it is.
`WantedLevelHistoryMenu` and `JailHistoryMenu` use it. `NameLookups.uuidOrNull` reads a stored actor
that may be a UUID or a system name.

A name typed into a form goes through the one async open:
`MenuNavigator.show(plugin, player, placement, PlayerTargetResolver.resolve(plugin, typed), target ->
...)`, where `target` is an `Optional`, empty for a name no account owns. The loading screen shows while Mojang
answers. A lookup that fails or times out fails the future: `show` logs it once and shows
`load-failed-status`, and the charge form's `act` lands it as `action-failed-status`. The form stores what was typed before `show`, in the field its
`reopen()` reads, so a refusal lands on the form with the text still in it. A found name whose screen
still has to load is `Opening.then(pending)`, as Look Up a Player's file is. Inside a confirmation's
`act`, the lookup is part of the future: `resolve(...).thenComposeAsync(..., mainThread(player))`, as
the wanted form does. A command uses `CommandPlayers.withTarget`.

**Forms.** A text box is `MenuDialogs.textBox(style, key, label, initial, maxLength)`, with a
`TextDialogInput.MultilineOptions` after it for a box several lines high. It sets the body width and
asks for the box, and cuts `initial` to `maxLength`, since Paper refuses a dialog whose box starts
longer than it may hold. No screen calls `DialogInput.text` or cuts its own initial value.
What comes back is read with `MenuDialogs.typed(response, key, maxLength)` and nothing else. A box's
length and the characters it takes are the client's to enforce, and a modified client enforces
neither, so `typed` cuts the value to the `maxLength` the screen passes, the one it made the box with
(no shared map remembers it: two boxes may share a key and differ in length), and drops the
colour-code character, control characters and format characters (the right-to-left override), a line
break kept. The box and the read are never longer than `MenuDialogs.LONGEST_TYPED`, whatever a file
asks for. A box that takes an amount, a page or a length of time is read one character longer than it
is made (`TypedAmounts.readLength`, `WHOLE_NUMBER_READ_LENGTH`), so a longer value arrives too long to
parse and is refused, not cut to one the box accepts. A choice from a list is read with
`MenuDialogs.chosen(response, key, offered)`, an `Optional` that is empty for anything not offered,
so nothing else it could hold is acted on; `chosen(response, key, offered, idOf)` gives the offered
value itself, so no screen maps an id back. `DialogWiringTest` fails any class but `MenuDialogs` that calls
`DialogResponseView.getText`.
An input has a label and nothing else; Paper's dialog inputs have no help text. A short
format hint goes in the label, in grey. Anything longer is a plain sentence in the body above the
inputs. A missing or malformed value shows the form again with what was typed and a red status line
naming the field and the fix: `MenuNavigator.replace(player, form, StatusLine.error(...))`, or
`Outcome.refused` from a `ConfirmScreen`. A save that fails after the form was accepted shows the
same way, in red on the form.

**Typed amounts.** `TypedAmounts.duration` reads a length of time from one text box, through
plugin-infrastructure's `DurationParserUtil` (`30m`, `2h`, `1d`). A jail time is read by the form's
`LongestJailTime` (`read(typed)`), with `JailTimeLimit.of(settings, hasPermission)` worked out each
time the form is drawn and each time it is sent, so `/hs reload` lands: `max-jail-time-hours` in
jailing-config.yml (72 as shipped), and `LongestJailTime.NONE` for staff with `admin.tools`, since the admin commands
that take a length of time have none and a form is no stricter with the same person. The charge form
and the jailing form ask it. The jailing form's limit is never below what the outstanding charges add
up to (`coveringCharges`): the box starts at that total, and **a form never refuses a value it put in
the box**: it is worked out again when the form is sent, is `max-jail-time-hours` alone when the suspect's record could not be read, since the box then opens empty, and the charge form takes `jail-time-initial` as well. A limit longer than the box can read is held to that (`JailTimeBox.readable`). The time box's label names the limit for a viewer who has one (`ConfirmScreen.inputs(style,
viewer)`), and a refusal line adds the limit's note at `%max_note%`; both say nothing of a limit to
somebody with none. No limit is its own shape, never a length of zero, which a form reads as
"no jail time". Adjust Sentence is an admin's screen and asks nothing. `TypedAmounts.wholeDollarsAsCents`
reads a fine in whole dollars. Both return a `Parsed`, and refuse rather than guess. A slider is only
for a range of about 20 steps or fewer, such as replay speed.

**Text.** No `→` anywhere a player reads it, and no sentence explaining why the screen is built the
way it is.

**Clicks.** The dialog's buttons share one `ClickHandlers`, and the first click runs its handler and
lets go of all of them: a handler captures its whole menu, and Adventure keeps every click callback
until it expires, so otherwise each sibling of the clicked button would keep the menu alive. A click
from anything that is not a player is dropped. Callbacks expire after an hour
(`MenuDialogs.CLICK_LIFETIME`), which bounds a dialog closed with escape and never clicked; a dialog
left open longer than that has to be opened again.

**An unavailable action must never be a button that reports failure into chat.** A dialog covers
the chat box, so the player never sees the message and the click reads as a dead button. There are
exactly two sanctioned treatments:

- **Leave the button out: pass `MenuButton.none()` in its place.** Use when the action does not apply
  to this player or this case at all, and the reason is already visible on screen. The method that
  builds the button returns a `MenuButton`, and `MenuButton.none()` when it does not apply. A line or
  an input left out is `MenuDialogs.noLine()` or `MenuDialogs.noInput()` the same way.
- **Render the label `.decorate(TextDecoration.OBFUSCATED)`** and, in the handler, show a dialog
  explaining why. Use when the action exists for everyone but is gated on progress the player can
  still earn. `LockedFeatureNotificationDialog` is the one for progress gates.

Always re-check the condition on click as well. The button was built when the dialog was, the
state can change while it sits on screen, and a click arrives from the client - never trust it to
have come from a button that was actually rendered. A permission is re-checked by the engine (see The
permission gate); the handler re-checks state. Every dialog closes after any click, so a handler that
finds the state gone never just returns: it shows the screen again with a red line saying why. The
case screen and the steps screen both use `InvestigationScreens.staleStatus` for a case that changed
under them; Void and Delete on a wanted point both answer `NOTHING_TO_TAKE_OFF`; Bail's Pay lets
`payBail` answer `NOT_JAILED`.

**What `DialogWiringTest` enforces.** It reads the bytecode of every concrete `MenuDialog`, with its
superclasses, lambdas and nested classes, and fails on:

- a call to `ActionButton.Builder.build()` or `DialogAction.customClick` - a button made outside
  `MenuDialogs`;
- a call to `ActionButton.Builder.width` - a width other than the style's;
- a call to `DialogType.multiAction` - a layout other than `MenuDialogs.screen`'s;
- a menu that is not a `NavigableMenu`.

It also reads every class of the plugin and fails on any but `MenuDialogs` that calls `Dialog.create`,
`DialogBase.builder` or `DialogBase.create`, or sets a `DialogBase.Builder`'s body or inputs: a dialog
made anywhere else would show the `noLine()` and `noInput()` that `MenuDialogs` leaves out.

A person still has to look at each screen in game. TESTING.md has the checklist.

## Configuration

Everything ships in the jar. Under `platform/paper-plugin/src/main/resources/`: `config.yml`,
`messages.yml`, `paper-plugin.yml`, and the tunable gameplay files under `game-config/` (menus,
clues, jailing, investigation lifecycle, notifications). The schema and `sql/migrations/` ship from
`core/src/main/resources/`. There is no `plugin.yml`;
`paper-plugin.yml` is the Paper-native one and gets `${version}` expanded at build time by
`processResources`.

Configs are read the way Realty reads them: Sponge Configurate, no code generation.

- A file maps onto a `@ConfigSerializable` **record** with a `@Setting("key")` component per key.
  Every reference-typed component is `@Required @NotNull`, so a key no file supplies fails the load
  by name instead of arriving as null; a primitive carries neither. A key the operator wrote with
  nothing after it is not missing: the loader reads it as the empty value of the type it is read as
  (see `BundledYaml` below), which is how a sound or a message is switched off. So a constructor is
  never handed a null, and a test that builds a record directly passes real values. The two
  minigame configs are classes read through their fields, each `@Required @NotNull` the same way.
  A default or a floor goes in the compact constructor, so the component already holds the value
  the plugin uses, and callers read the accessor (`config.projectileSpeedBlocksPerSecond()`). No
  config record has a second getter beside a component. Where one setting bounds another, the
  bound is applied in the compact constructor from the parameters, in order, never through a
  method of the record: a method reads fields that are not stored yet and sees zero.
  `ConfigDefaultsTest` holds those. A component read as another type, or in another unit, has an
  accessor named for what it returns: `fugitiveGraceSoundFirstKey()`, `cameraGameMode()`,
  `postDeathBehaviorMode()`, `leadInMs()`. A floor or a default is never such a method.
  Anything a file is read into, or that such a type implements, is named `XSettings`, every config
  record and the two minigame classes included. `XConfig` is only ever a class built from one. The
  accessor on the plugin class keeps the word an operator knows the file by: `plugin.jailingConfig()`
  returns a `JailingSettings`. No two config types share a simple name, nested ones included, since
  `ShippedConfigTest` finds a type by it and fails on a pair.
- **A value that is switched off by leaving it blank is a string that is never null.** A sound, a
  link, a template, a government, a webhook url: a key written with nothing after it reads as `""`,
  and one left out is the shipped value. The compact constructor strips what it reads as a name
  (a MiniMessage template is left unstripped) and never checks for null, and the
  record has a method named for what it asks that says whether it is on:
  `playsStepChangedSound()`, `hasOpenCaseLink()`, `hasDefaultFineGovernment()`, `hasUrl()`,
  `drawsFirearmTracer()`. A reader asks that method and then reads the component; it never
  null-checks, and it never wraps the component in an `Optional` or `Objects.requireNonNullElse`.
  A config record has no `Optional` accessor and no nullable component. What a blank value switches
  off, a method rendering or resolving it answers as empty: a blank message template is an empty
  `Optional<Component>` from the method that renders it (`getReleasedNotification`,
  `getActionBar`), and the caller sends nothing; a blank ejection world is an empty
  `ejectionWorldName()`. A setting that has a
  shipped default and is not a switch (the log level, a blank host or user) holds that default when
  blank, in the constructor. So do `wanted-reasons-separator` and `wanted-reasons-empty`
  (`JailConfirmMenuSettings`): the joined reasons are stored in a jailing's reason and split again by
  that separator when a case is erased, so the record's two components are the one source every
  reader uses - the jail screen, `SurrenderService`, `JailNotificationServiceImp` and
  `CaseRecordEraser`. `ConfigBlankSwitchTest` and `ConfigBlankTemplateTest` read each kind blank,
  absent, as whitespace and set, through the plugin's own loader. The comment above the key says
  what a blank, a zero or a value that is too small does.
- **A sound is read through `SoundKeys.of`**, which is empty for a blank value and for one that is
  not a sound key. A type that names sounds implements `SoundSettings`, and the loader refuses each
  written value that is not a sound key once, as the file is read, naming the key, the value and
  the fix; it then plays nothing. No caller parses a sound key of its own or warns when it plays.
  `ShippedConfigTest` fails on a text key with the word `sound` in it that the type's `soundKeys()`
  leaves out. The taser's and the pepper spray's particle are read the same way, through
  `ParticleNames`, and so are the replay's two firearm particles (`ShippedConfigTest` holds every `*-particle` key to it).
- Where the class the plugin uses needs a logger to report a refused entry, holds state derived
  from the file, or is a dialog view bound to per-use placeholders, that class is named `XConfig`
  and is built from the `XSettings` record - `registerTransform(..., JailMineSettings.class, s -> new
  JailMineConfig(s, logger), ...)` - the way Realty builds `RealtyTags` from `RegionTagSettings`.
- Register it in `registerConfigs()`. `ConfigManager` loads every registration at boot and on
  `/hs reload`, **all or nothing**: it reads and prepares every file off the main thread first, and
  stores them only when all of them read, every one in a single task on the main thread, so the
  main thread never sees one config new and another old. Its future completes after that task, back
  off the main thread, and fails when the server refuses the task. One registered file that is not valid YAML or not UTF-8
  text, or a transform that throws, fails the whole load with a `ConfigLoadException` and stores
  nothing, so the settings and the message lines in force before the reload stay. A value of the
  wrong type is not a failure: `ConfigMapping` uses the shipped value for that key and warns.
  **What an operator adds has nothing shipped to fill it from.** An entry inside a map the plugin
  ships, such as a webhook under `webhooks`, is left out with a warning naming the entry, the key
  and what to write when it is not a section, is written with nothing under it, lacks a key, has a
  number or switch written with nothing after it, or holds a value of the wrong type; the rest of
  the file loads. A blank `url` is not one of these: it switches that webhook off. A driven-clue
  file an operator adds is not registered: it is read through `BundledYaml.loadOwn` and
  `ConfigManager.readOwn`, where a text or list key it lacks reads as blank, exactly as a blank one
  does, and a number or switch (`enchanted`) it lacks reads as zero or false, silently, as it always
  has; one written blank reads the same, with one warning naming the file and the key. A clue with
  no namespace, key, `trigger-attack-type`, material or item name is refused where the clue is
  built, and so is one with a `nexo-identifier`: a clue's item is always built from its material,
  name and lore (`DrivenItemImp`), never from Nexo, which only tools use. Each refusal skips that one
  file with a warning naming it and the key, and the other clues load. The driven clues are a
  part of that load (`registerPrepared`): the folder is read with the files and the new set is
  stored in the same task, so a reload has finished only once they are in. A config a
  transform builds, as `JailMineConfig` is built from `JailMineSettings`, is built in the first
  pass, so a transform must not change anything outside the object it returns.
  `ConfigYaml.loader()` is the only loader builder; build no other.
- **`config.yml` and `messages.yml` are in the registry but hidden** (`registerHidden`,
  `registerHiddenFile`), so they load and swap with the rest and `/hs admin config` neither lists
  nor shows them. `config.yml` holds the database password. `messages.yml` is a tree of lines and
  not a record, so the inspector has no fields to show for it (it was never listed). The store of
  `config.yml` applies the log level and display texts; the store of `messages.yml` is
  `Messages.apply`, which runs on the main thread with the other stores; the container is a
  concurrent map that is never empty during a swap, so a line sent from another thread meanwhile
  still finds one.
- **A failed reload tells the sender.** `/hs reload` says nothing was changed and lists each file
  with its reason (`reload.failed-kept-result`, `reload.failed-file-result`). The Reload button on Admin Tools
  keeps the result on its own screen: the first failed file and how many more there are, the
  console has them all (`reload.failed-status-result`, `-more`). `ReloadFailure` is what both use. A failure
  that came after the configs were stored keeps the generic line.
- **Boot reads three files early, silently, and stops at once if one is unreadable.** `onEnable`
  reads `config.yml` for the log level, for `mysql.enabled` and for the display texts of its first
  lines, and `messages.yml` for the lines it sends. `onLoad` reads `police-regions-config.yml`
  because WorldGuard accepts flags only then. A file that is missing is copied out of the jar and
  read, as on a fresh install. One that is unreadable (not valid YAML, or not UTF-8) logs one line
  naming the file, the reason and the shipped copy (`ConfigManager.unreadableLine`) and disables the
  plugin before anything else is registered; for `onLoad` the line is kept and `onEnable` acts on it
  first. The early reads (`ConfigManager.peekNow`, `Messages.loadEarly`) say nothing otherwise: the
  full load reads every file again and reports each missing key once. `startDatabase` reads
  `mysql.enabled` from the full load's settings like the rest of the database's.
- Every config on the plugin class is a final `AtomicReference` set with `::set`, `pluginSettings`
  included, and so is every config a class is handed through a setter, as the two menu config
  providers are (`ConventionTest`).

`BundledYaml` reads an operator's file beside the shipped one. A missing file is copied out of the
jar byte for byte. After that **the plugin never writes an operator's file**. A key the shipped
file has and the operator's lacks is filled in memory from the shipped file, and the load warns
once per file, naming the keys and the reference copy to take them from. Only an **absent** key is
filled - Configurate's `mergeFrom` also fills a blank string or an empty list, and blank is how a
template is switched off, so it is not used; `YamlText.contains` tells a key written with nothing
after it from a key that is not there. A section written with nothing under it switches nothing
off: it is filled from the shipped one, and the warning names its keys.

**The loader is the one place a blank becomes a value.** A key written with nothing after it parses
as absent. `BundledYaml.load(path, type)` finds every key written in the text (`YamlText.keyPaths`)
and gives each one that parsed as absent the empty value of the type the record reads it as - an
empty string, list or map - by the type's declared `@Setting` keys (`ConfigKeys.typeAt`), through
nested records and map values. It goes by the type and not by the shipped file, so a key in an entry
the operator added, which nothing ships, is blanked the same way. A number, a switch or an enum has
no empty value, and reading it as zero or false would be a guess: it takes the shipped value with a
warning ("is not set. Using the shipped value"), and where nothing is shipped it is refused like a
missing key (`ConfigMapping.read(Loaded, ...)`). A leading byte-order mark is ignored. `messages.yml`, a tree of lines read with
`load(path)`, reads a bare key as an empty line. A reference copy of each shipped file is rewritten under
`defaults/` on every load: `diff defaults/x.yml x.yml` shows an operator what a version added. A
folder read by listing it (`driven-clues/`) is given each shipped file once and remembers it, so a
file an operator deletes stays deleted. Never save a file back through Configurate: its YAML
loader reads with comments switched off, so a save strips every comment in the file.

Player-visible strings and numbers belong in config, not in Java. Recent work has
consistently moved hardcoded values out into `game-config/`.

Three rules, each learned the hard way:

**The comment in the shipped file is the documentation.** It is the only copy - Java carries none -
and it reaches a fresh server in the file itself and an upgraded one in the reference copy. When the code a comment
describes changes, change the comment. `ShippedConfigTest` refuses a shipped key without one.

**A key the record reads must ship.** A key an operator's file lacks is filled from the shipped
file and from nowhere else, so a key the record reads that the shipped file lacks reaches no server
and reads as zero or null forever. `ShippedConfigTest` checks both directions.

**Refuse a malformed value; never guess at it.** A value that is wrong but still works
stays wrong forever, because nothing forces anyone to look at it. Skip the entry, and
make the warning name the fix (`Write '30s' for seconds or '30m' for minutes`) rather
than only saying it is invalid. Check the blast radius first — in `JailMineConfig` the
lists are length-checked before parsing, so a refused entry costs one block its
reduction and the mine stays up. A blank value is different: that is often a documented
"disable this" switch.
`ConfigMapping` does this for every file on type errors: a value that cannot be read as its type is
replaced by the shipped value for that one key, with a warning that names the key, the value and
the shipped value in use. A number a constraint refuses is the same: `@NotNegative` on a number
component (`max-jail-time-hours`) makes a negative a refusal at that key, so a typo cannot turn a
limit whose 0 means "none" off. The constraints are registered with the object mapper in
`ConfigYaml.loader()`. A floor in the compact constructor is for a value that is too small but
still means what it says; a value that is a mistake is refused this way.

## Dependencies

`compileOnly` for everything the server provides at runtime — paper-api, WorldGuard,
packetevents, Nexo, Vault, EssentialsX, Treasury, PlaceholderAPI, LuckPerms, Floodgate,
Directions, PlayerNotifications, Namebook.

Shaded in: `plugin-infrastructure`, `configurate-yaml`, `mybatis` and `pathetic`.
All four are relocated under `com.minecraftcitiesnetwork.homelandsecurity.libraries`, in
`homelandsecurity-shared-relocation`: this plugin joins other plugins' classpaths, and two plugins
bundling different versions must not fight over one package. A library the plugin starts shading
is added there, by its exact package. Shadow rewrites matching string constants as well, so a
prefix as wide as `com.minecraftcitiesnetwork` would rewrite the class name `IntegrationResolver`
looks Namebook up by, and would relocate the plugin's own classes, which share that prefix.
`checkShadedJar`, which `build` runs every time, reads the jar and fails on a class outside the
plugin's package, on a listed library with nothing under `libraries/`, on a missing main class, and
on the Namebook name no longer in `IntegrationResolver`.

**Check `plugin-infrastructure` before writing a utility.** It is the network's shared
library and is easy to miss: `SchemaMigrator`/`MigrationStep`, `DurationParserUtil`,
`MessageContainer`, `CurrencyFormatter`, `DateFormatter`. Duration parsing in
particular goes there — `DurationUtil` here is formatting only.

Per `paper-plugin.yml`, WorldGuard and packetevents are hard depends. Twelve are soft —
PlayerNotifications, Nexo, Vault, Essentials, Directions, floodgate, Namebook, Treasury,
PlaceholderAPI, LuckPerms, WeaponMechanics, MechanicsCore — and must be null-checked or
feature-gated.

Names and skins go through `ProfileService`; the plugin's own callers that must tell an unreachable
name service from nobody by that name use `AccountLookups` (`plugin.accountLookups()`), which the
same `ProfileServiceImp` implements. A Java name comes from Namebook when it is installed
and from Paper's profile lookup when it is not; `NamebookNameSource` is the only class that names
Namebook's types, and it is reached only through `findNamebook()`, for the same reason
`registerPlaceholders()` is a method of its own. A skin is Paper's `textures` `ProfileProperty`.
`IntegrationResolver` decides which one backs each service; the null-object
implementations (`UnavailablePayoutServiceImp` and friends) are what a missing plugin
falls back to.

## Commit style

Short imperative sentences describing the player-facing or behavioural effect, not
the mechanics of the edit:

    Put the case facts back on the case screen
    Confirm before closing a case
    Identify investigations by case reference, not by title
    Stop showing raw UUIDs to players

## Branches

`master` is trunk: the PR target, and what feature branches come off. The workflow builds every pull
request, whatever it targets, so each branch of a stack is built, and every push to `master`.
