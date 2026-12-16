# Playbook alignment, stage 8: modules, release, packages

## Goal

Split the plugin into the playbook's three Gradle modules, publish the api, set the version for the
next release, and then group the packages by feature.

## Decisions already made

Asked on 2026-11-23, with the findings in front of the question:

- **Split into `api`, `core` and `platform:paper-plugin`, and publish `api`.** No project on the
  development machine compiles against the api today. The split was chosen anyway.
- **Move every package to packages by feature, api included.** It was planned as the last branch of
  the stack. It is branch 21 of 24: the base package was renamed on the branch before it, and three
  branches build on it.

## Part A: the api stands on its own

Twenty-seven of the api's 213 files named the plugin class or something under `internal`. A module
cannot depend on the module that depends on it, so each link was cut.

| What the api did | What it does now |
|---|---|
| Factories built value types that lived under `internal` (dates, locations, attacks, corpses, record entries) | Those 26 classes live in the api, beside their interfaces. They depended on nothing else. |
| Factories built real implementations: `DrivenItemDto.of`, `DrivenItemClueDto.of`, `DrivenItemClue.from`, the `ItemClue` factories, `PacketNPC.fromPlayer` and `fromSnapshot`, `PacketBrushableAdapter.of` | Removed. All but one had no caller. The one caller builds the implementation itself. |
| `BrushableAdapter.apply` and `PacketBrushableAdapter.refresh` took the plugin | They take no plugin. The adapter was already built with it. |
| `JailingManager.getActiveSentence` returned the database row | It returns `SentenceSnapshot`, a contract the row implements. |
| `JailHistoryDto.loadEntry` took the database row | Moved to `JailingManagerImp`, its one caller. |
| `InvestigationAccessHelper`, 460 lines of rules built with the whole plugin, lived in the api | Moved under `internal`. |
| `HomelandSecurityApi` handed out 13 config objects and three internal classes, and had a static `instance()` | It lists managers and services by their contracts. Another plugin finds it through the server's services. |

`ConventionTest.theApiStandsAlone` fails on an api file that imports the plugin class or anything
under `internal`.

Nothing the api publishes is named `Imp`. The suffix is for an implementation, outside the api, of an
api interface. Twenty-five classes in the api were named so:

- Nine plain records were merged with their interface into one record of the interface's name:
  `TimestampDto`, `TimeDto`, `DateDto`, `LocationDto`, `BlockPositionDto`, `DescribableDto`,
  `KeyedDescribableDto`, `JailHistoryDto` and `WantedLevelHistoryEntryDto`. Each had one
  implementation. The interface's factories, defaults and nested types moved into the record.
- The attack and clue classes keep their interfaces, which the rules branch on with `instanceof`, and
  are named for what they are: `RecordedAttack`, `RecordedWeaponAttack`, `RecordedClue`,
  `RecordedPlayerCorpse` and the rest.
- `DescribableImp` and `KeyedDescribableImp` are `SimpleDescribable` and `SimpleKeyedDescribable`.
  Their interfaces have other implementations.

`ConventionTest.noImpInTheApi` fails on a class in the api module named `Imp`.

This is a breaking change to the api, which a major version allows.

## Part B: three modules

Dependencies run `platform:paper-plugin` to `core` to `api`.

- **`api`**: the 232 files of the api package. It compiles against Paper, packetevents and
  WorldGuard, because its contracts hand out their types.
- **`core`**: persistence and rules, 249 classes. All 81 mapper and entity files, the stores,
  `HomelandDatabase`, the migrator with its SQL, and the rules that decide blame, records and
  debts, with whatever they name.
- **`platform:paper-plugin`**: the rest, 623 classes: the plugin class, commands, dialogs,
  listeners and tools. Every config and message file, and every test.

### How core was chosen

Not by hand. A class may be in `core` only if it and everything it names can be built without the
plugin module. The dependency graph of all 1,111 classes was read from the compiler, and `core` is
what the persistence and rule packages reach, among the classes that do not reach the plugin class.
That set needed no code change. It brings eight classes from the dialog and management packages
with it, such as `ListQuery`, because a rule names them.

Two persistence classes stay in the plugin module because they reach the plugin class:
`RecordVoidStore` and `MurderInvestigationPersistenceService`.

`core` is not free of Paper. The rules are written against Bukkit's events and items, as the api's
contracts are. The playbook allows this where a plugin cannot avoid it.

### What stays put

- **Package names.** Nothing was renamed in this part. Part C renames them.
- **The jar's name**, `HomelandSecurity-<version>.jar`. The playbook's template would call it
  `homelandsecurity-paper`. An operator's deploy script knows the current name.
- **`run/`**, at the repository root.
- **All tests in the plugin module.** They are built from the production classes of every module
  (`fixtures/Fights`), so they need all three. A test that reads another module's files reaches
  them through `fixtures/Modules`, which finds the repository root by its `settings.gradle.kts`.

## Part C: packages by feature

The code was packaged by layer: `internal/command`, `internal/data/config`,
`internal/gameplay/engine/listener`, `internal/gameplay/engine/ui/dialog`, `internal/util/database`.
A feature was spread over six or seven of them. It is now packaged by feature, in `core` and the
plugin module alike, and `internal` is gone.

- **1,314 files moved**, the tests among them. A feature's command, listeners, screens, settings
  records, mapper, entity and rules share its package: `jail` holds `BailCommand`,
  `JailHistoryMapper`, `JailingSettings`, `JailingManagerImp` and the jail screens.
- **The api keeps its `api.` prefix** and takes the same feature names: `api.investigation.fight`,
  `api.jail`, `api.record`.
- **A test sits in its subject's package**, so it still reaches what is package-private.
- **A listener sits beside the service it calls**: `DuelListener` in `duel`, `OwnDeathListener` in
  `emergency`.
- **What features share keeps a package of its own**: `dialog` (the menu engine), `command` (what
  commands share), `config`, `database` (the pool, the migrator, the mapper list), `text`, `util`.
  The playbook warns against a `utils` package; these hold what no one feature owns.
- **The plugin class stays in `paper`**, `com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity`,
  so `main` in `paper-plugin.yml` does not change.

The base package was renamed first, from `net.democracycraft.homelandSecurity` to
`com.minecraftcitiesnetwork.homelandsecurity`, as a whole-tree move of its own on the branch before
this one, so this move changes packages under one base and never the base itself.

The mapping was a list of rules over the old package and the class name. `git log --follow` on a
file shows where it came from for all but about twenty small files in each of the two whole-tree
moves (19 in this one, 21 in the rename of the base package), mostly api interfaces of ten or a
dozen lines: their package line and imports are more than half of them, so git's default 50% rename
detection reads each as one file deleted and another added. `git log --follow -M20%` follows every
one of them. A script applied it: it rewrote package lines, imports and qualified
names, added an import where a neighbour left the package, and dropped one the package now holds.
Eight declarations reached through package access across a new boundary were made public:
`LiveCases` and its `IN_SCOPE`, `LedgerMessages` and its `fit`, `TreasuryGovernmentAccounts` with
`treasury` and `find`, and `HelpCommand.show`. `TreasuryGovernmentAccounts` and its two methods are
package-private again: `TreasuryFineCollection` moved into `economy`, beside the other Treasury
classes, so every class that names Treasury's types is in one package and is built only when
Treasury is there.

Tests that found classes by folder now find them by kind: mappers (an interface with a method that
carries a MyBatis annotation, and the one interface each of those extends), and the config wrappers `ConventionTest` exempts (a class named `...Config` or
`...Settings`). Listeners and the api were already found that way.

### The three largest packages, by sub-feature

Packaged by feature, `investigation`, `record` and `jail` held 122, 102 and 71 files at their top
level, in core and the plugin module together. Each is split by what its classes do, beside the
sub-packages `investigation` already had (`fight`, `clue`, `step`, `progress`, `intent`):

- `investigation`: `board`, `detail` (the case screen and what it opens), `admin` (Case Admin),
  `lifecycle` (claims and the inactivity drop), `attribution` (blame and self-defence), `hazard`,
  `storage` (the case's own rows), `solved` (what a solved case sets off) and `search` (Admin
  Search). The steps screens joined `step`, the progress settings `progress`.
- `record`: `wanted`, `board` (the wanted board), `file` (the player file), `voiding` (which took
  the void screens out of `audit`) and `audit` (which took `CaseAudit` and `CaseAuditor` out of
  `voiding`).
- `jail`: `bail`, `surrender`, `processing`, `escape`, `inventory` (the property room) and `mine`.

What the sub-features share stays in the parent: the case classes and `CaseScreens`, the record
manager and the eraser, `JailingManagerImp` and jail history. Four groups left for the feature they
belong to: the kill limit's manager, counts and listener to `killlimit`; the debt screens to `fine`;
`TreasuryFineCollection` to `economy`; Admin Search from `record.audit` to `investigation.search`.
The api keeps its packages. 284 files moved, with the same compiler-based tool. It made public the
15 declarations a class reached across a new boundary: `PlayerFileMenu.isFileOf`, `load` and
`fileOrRecord`, `PlayerActionConfirmMenu.trackKind`, `CaseScreens.titlePlaceholders`, `statusLine`,
`openById`, `afterLeaving` and `leaveCase`, `CaseBoardMenu.load`, `InvestigationScreens.load`, and
`CaseAdminAccess` with `mayOpen`, `CaseAdminMenu.access` and `open`. Each is a screen or opener that
two sub-features share. A Javadoc link that named a neighbour by its simple name now imports it,
which the compiler's reference check holds.

## Release

- **Version `2.0.0-SNAPSHOT`.** The next release is a major version because upgrading needs an
  operator: V10 renames every table, and `/hs admin wanted add` takes its fine as a number before
  the reason. The api changed too.
- **`homelandsecurity-publish`** in `buildSrc`, applied by `api` alone. The artifact is
  `com.minecraftcitiesnetwork:homelandsecurity-api`, with a sources jar and a javadoc jar. (It was planned as
  `net.democracycraft:homelandsecurity-api`; the coordinates and the package were renamed before 2.0.0.)
- **`.github/workflows/deploy.yml`** runs when a GitHub release is published. It fails when the tag
  differs from `gradle.properties`, runs the full build, and publishes `:api`.
- **The repository is `maven.minecraftcitiesnetwork.com`**, written in the workflow. The playbook
  keeps the address in a secret; the owner chose not to on 2026-11-23, since the build already
  downloads from it. The account is the repository secrets `MAVEN_USERNAME` and `MAVEN_PASSWORD`,
  which already exist.

## Verification

- `./gradlew build`: every test passes, Checkstyle on all three modules.
- The shaded jar holds the api and core classes, `schema/tables.sql` and the migrations, and no
  unrelocated library.
- The run server boots from the new layout and applies all ten migrations to an empty database.
- `./gradlew :api:publishMavenPublicationToMavenLocal` produces the jar, the sources jar, the
  javadoc jar and a POM.
- The live-server tests, after the module split and again after the package move.

## Known limitations

- **Neither workflow has run.** Nothing has been pushed.
- **The api module has no tests of its own.** Its value types are tested from the plugin module.
- **The published POM lists Paper, packetevents, WorldGuard and `org.jetbrains:annotations`**, since
  the api cannot be compiled without them.
- **`core` cannot be used without Paper on the classpath.**
