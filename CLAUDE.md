# HomelandSecurity

Paper 1.21.8 plugin for DemocracyCraft: police work, investigations, jailing, and
crime-scene clue gameplay. Java only (no Kotlin sources despite the Kotlin plugin
being applied). ~620 source files, plus ~30 test files.

## Build

Gradle 9.6.1 via the wrapper. The Java 25 toolchain is auto-provisioned into
`~/.gradle/jdks` — the machine's default JDK is 21, so always go through `./gradlew`.

- `./gradlew build` — compiles, runs the tests, produces the shaded jar
- `./gradlew compileJava` — fastest correctness check while iterating
- `./gradlew test` — the test suite; seconds, no server and no database
- `./gradlew runServer` — boots a real Paper 1.21.8 server against `run/`, staging
  `game-config/` into the plugin data folder first (it is not in the jar, so without
  that the server comes up on defaults)

`TESTING.md` covers what is automated, what needs a person, and the manual checklist.

`-Xlint:all` and the annotation processor's `-Averbose` are scoped to `compileJava`.
Don't introduce new warnings.

## Tests

Plain JUnit 5 with AssertJ. `./gradlew build` runs it.

Three kinds, and the middle one is the unusual one:

- **Rule tests** cover the pure logic that decides things about players: who a case
  blames (`MurderInvestigationFactoryTest`), whether a killing was self-defence,
  how someone died, whether a stored row survives the round trip. Every defect in
  the "bystanders" incident lived in code of exactly this shape, so this is where a
  change to blame, sentencing or attribution earns a test.
- **Wiring tests** (`wiring/`) check the things that fail *silently*, which is this
  codebase's characteristic failure mode:
  - `DialogWiringTest` — runs `DialogFactoryImp.parse` over all 36 `@Dialog`
    controllers, plus the two checks it does not make: a handler whose button id
    matches nothing, and a button that is live and clickable and does nothing.
  - `ConfigDriftTest` — every key a config class reads exists in its YAML, and every
    key in the YAML is read by something. The generated loaders only assign a field
    when the key is present, so a typo leaves it null and says nothing.
  - `SchemaSnapshotTest` / `MigrationsTest` — the generated DDL against a checked-in
    snapshot, and the migration list against the files it names, the tables those files
    name, and a checksum per file. **Never edit a migration that has shipped.** The
    migrator skips every step at or below the version a database has recorded, so a
    correction reaches new servers and leaves production exactly as it was — which is how
    a broken V2 survived being fixed, and why there is a V4. Add a version instead. Note
    also that table names come from `@Table` and do not all follow the underscore
    convention: `murder-investigations` has a hyphen, and V2 named the underscore form and
    so matched nothing, while its own test built the wrong name too and passed. `CREATE TABLE IF NOT
    EXISTS` does nothing to an existing table, so changing a `@Column` needs a
    migration alongside it: a file in `src/main/resources/migrations/` and a
    `MigrationStep` in `HomelandSecuritySchemaMigrator.STEPS`. Migrations run before
    the tables are created, so each one must be safe against a database where the
    table does not exist yet. See `src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md`.
  - `ConventionTest` — permissions declared match permissions checked, every listener
    is registered, every `Imp` implements an `api` interface, and no `@ConfigValue`
    comment contains a double quote (see Configuration).
  - `SoftDependencyLoadingTest` — reads the bytecode of `initIntegrations` and fails if
    it names a class from a plugin that may be absent. `registerPlaceholders()` is a
    separate method for exactly that reason; inlining it compiles cleanly, reads as a
    simplification, and breaks every server without PlaceholderAPI.
- **Database tests** (`database/`) run the migrations and the generated DDL against a
  real MySQL through Testcontainers. H2 and SQLite both reject what this plugin emits
  (`ENGINE=InnoDB`, `utf8mb4`, backtick quoting), so nothing embedded can stand in.
  They **skip themselves when Docker is not running**, which keeps the suite usable —
  but it means a green local build does not prove the migrations work. CI has Docker.

  If they skip when Docker *is* running, it is the API version: Engine 29 answers 400
  below 1.41 and the client negotiates older. The `test` task pins `api.version` and
  points at the socket; a Gradle test JVM inherits no shell environment.

Build fixtures out of the production `*Imp` classes (`fixtures/Fights`), not
hand-written stubs. The attack types nest — `ProjectileAttackDto` is a
`WeaponAttackDto` is an `AttackerAttackDto` is an `EntityAttackDto` — and the rules
branch on `instanceof`, so a stub declared as a bare `AttackerAttackDto` is a shape
production never builds. The test would pass while exercising a branch the real code
cannot reach.

When a round-trip test needs values, give every field a **distinct** one, and keep
timestamps far from both zero and now. Two transposed constructor arguments once
made every stored time read back as 1970; a fixture full of zeroes and repeated
values hides exactly that.

## Layout

`src/main/java/net/democracycraft/homelandSecurity/`

- `api/` — interfaces and value types. This is the contract other code depends on.
- `internal/` — implementations, split by concern: `gameplay/`, `command/`, `data/`,
  `driven/`, `service/`, `util/`.

Implementations of an `api` interface are named with an `Imp` suffix
(`InvestigationManager` → `InvestigationManagerImp`). ~100 classes follow this.

Prefer adding to `internal/`. Only touch `api/` when the contract genuinely changes,
since it is the surface other plugins compile against.

## Wiring

`HomelandSecurity` is a ~2800-line `JavaPlugin` that most classes used to take whole and
reach through. New code takes what it actually uses:

```java
new AttacksModule()                                   // needs nothing
new FugitiveStatusModule(bootstrap.getFugitiveStatusDaoRepository())
new InvestigationScannerLocations(this::getDatabaseBootstrap, getComponentLogger())
```

Choose the form by what the dependency is:

| Dependency | Inject as | Why |
|---|---|---|
| A manager or service already built | the interface | the class becomes constructible with a fake |
| **Any config object** | `Supplier<XConfig>` | `/hs reload` **swaps the instance** |
| Built later than its consumer | `Supplier<Dep>` | preserves today's lazy resolution |
| Scheduler, `NamespacedKey`, task ownership | keep `Plugin` | genuinely needs it |

The `Supplier` distinction is not stylistic. `ConfigLoader` reassigns the field on every
load (`config -> this.brushableAdapterConfig = config`), so a constructor that takes a
config *value* holds a stale one forever after the first reload — silently, and only
visible to whoever runs `/hs reload`. Same for anything built during `lateInit` and
consumed by something constructed in `onEnable`: resolving it eagerly throws
`IllegalStateException("... is not initialized yet.")` at construction. There are 94
such getters.

A domain object that needs to announce something takes an `EventPublisher` rather than
calling `Event.callEvent()` inline — that one call was the only thing tying
`WantedLevelManager` and `JailHistoryManager` to a running server. It defaults to
Bukkit's own dispatch, so production is unchanged and a test passes a lambda.

## Commands

Cloud 2.0 over Paper's Brigadier, shaded and relocated. `paper-plugin.yml` deliberately
declares **no** `commands:` block — everything registers through `PaperCommandManager`
in `registerCommands()`.

Each command is a record implementing `HomelandSecurityCommandBean`, returning its
`Command` objects from `commands(builder)`. Add one by writing the bean and adding it to
the `List.of(...)` in `registerCommands()`. Custom argument parsers live in
`command/parser/`, and both already catch `RuntimeException` for the case where a
command is used before the config it reads has loaded.

## Text

Nothing formats a player-visible value at the call site.

- **`Messages`** — keyed lines from `messages.yml`, with the shared `<prefix>`. Bind
  runtime values with `Messages.value(...)`.
- **`MiniMessageUtil`** — renders a `game-config/` template. Placeholder map keys carry
  their percent signs (`"%name%"`, not `"name"`), and each value is bound as an
  *unparsed* tag, so player-authored text can never become markup. A stored
  `<click:run_command:'/op evil'>` would otherwise run as whoever clicked it.
- **`PlayerNames`**, **`DisplayValues`**, **`CaseReference`**, **`DurationUtil.format`** —
  names, enum and timestamp labels, case references, durations. Never a raw UUID.
- **`StyledLog`** — console output. A UUID is the right thing there.

## Attribution

A fight holds every hit between everyone drawn into it, so **nothing about one death may
be read off the whole fight.** Doing that named bystanders as murder suspects in
production, and the cleanup had to be run by hand against the live database.

It also outlives the people who leave it — a fight stays alive while anyone in it keeps
swinging — so **nothing about one death may be read off the whole fight in time either.**
A punch thrown twenty minutes earlier by somebody who had walked away was still charged
when a cactus finished the job.

Scope to the victim and to the exchange, through `internal/gameplay/investigation/`:

- `CaseAttribution.resolvePerpetratorIds(fight, victim, rule)` — who the case names. The
  killer always; anyone else who dealt at least a fair share of the damage; nobody at all
  when the killing blow was not a player's.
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
server tunes, so publishing the formula would make every adjustment a breaking change.

A **fair share** is the player damage dealt in the window divided by the number of players
who dealt it. Measured as a share and not a fixed amount, because eight people killing
somebody together are an eighth each and any fixed bar excuses all of them.

`wasLethal` is stamped by `KillingBlows` when the victim actually dies, and by nothing
else. It used to be guessed at damage time from `health - finalDamage <= 0`, before the
event had finished resolving, so every hit a totem or a later handler saved somebody from
was recorded as having killed them.

`SelfDefenceResolver` is recomputed on load, so the stored `self_defence` column is a
cache. Keep it that way: it was the source of truth once, and every case decided under
a wrong rule kept its wrong answer for good. It takes the same `AttributionRule`, so a
case cannot weigh charges on the last thirty seconds and judge self-defence on the whole
brawl.

## Imports

Refer to types by their simple name and put the qualification in an `import`. A
fully-qualified name written inline — `java.util.List<String>`,
`@org.jetbrains.annotations.Nullable`, `new java.util.HashMap<>(...)` — is not allowed.

There are only two reasons to write one:

- **Selective classloading.** Referencing a soft-depend type (Nexo, Vault, EssentialsX)
  from a path that must stay loadable when that plugin is absent. An `import` alone is
  harmless, but a field or signature naming the type forces the class to resolve, so keep
  the reference inline and behind the feature gate.
- **A simple-name collision.** Two types in one file share a short name and only one can
  be imported. This is why the dialog menus qualify Paper's
  `io.papermc.paper.dialog.Dialog` and `io.papermc.paper.registry.data.dialog.body.DialogBody`:
  the simple names belong to DemocracyLib's `@Dialog` annotation and `DialogBody`.

Anything else — a type used once, a type only in a signature, reflection helpers —
gets an import.

## Dialog menus

Menus are controller classes annotated `@Dialog`, with `@DialogButton` provider methods and
matching `@DialogButtonHandler` methods, built by DemocracyLib's `DialogFactory`.

**An unavailable action must never be a button that reports failure into chat.** A dialog covers
the chat box, so the player never sees the message and the click reads as a dead button. There are
exactly two sanctioned treatments:

- **Return `null` from the `@DialogButton` provider** — the factory skips it (`if (result == null)
  continue`). Use when the action does not apply to this player or this case at all, and the reason
  is already visible on screen. Annotate the return `@Nullable`.
- **Render the label `.decorate(TextDecoration.OBFUSCATED)`** and, in the handler, show a dialog
  explaining why. Use when the action exists for everyone but is gated on progress the player can
  still earn — `LockedFeatureNotificationDialog` is the one for progress gates.

Always re-check the condition in the handler as well. The button was built when the dialog was, the
state can change while it sits on screen, and a click arrives from the client — never trust it to
have come from a button that was actually rendered.

## Configuration

Two separate things, easy to confuse:

- `src/main/resources/` — ships inside the jar: `config.yml` (database and a few
  display fallbacks), `messages.yml`, `paper-plugin.yml` and `migrations/`. There is
  no `plugin.yml`; `paper-plugin.yml` is the Paper-native one and gets `${version}`
  expanded at build time by `processResources`.
- `game-config/` — the tunable gameplay files (menus, clues, jailing, investigation
  lifecycle, notifications). These are tracked in git and edited directly.

Player-visible strings and numbers belong in config, not in Java. Recent work has
consistently moved hardcoded values out into `game-config/`.

Three rules, each learned the hard way:

**A comment lives in two places and they must agree.** The `@ConfigValue(comment = ...)`
is what gets written into a freshly generated config; the comment in `game-config/` is
what an existing server reads. Change one and change the other, or an admin setting up a
new server reads a different description from one editing an existing file. 75 of 511
keys had drifted, and six of those documented behaviour the code did not have.

**No double quote in a `@ConfigValue` comment.** DemocracyLib's annotation processor
writes the comment into the generated loader as a Java string literal without
re-escaping it, so a `"` closes the literal and the generated file does not compile —
with the error reported against generated code, several steps from its cause. Use
single quotes. `ConventionTest` refuses one.

**Refuse a malformed value; never guess at it.** A value that is wrong but still works
stays wrong forever, because nothing forces anyone to look at it. Skip the entry, and
make the warning name the fix (`Write '30s' for seconds or '30m' for minutes`) rather
than only saying it is invalid. Check the blast radius first — in `JailMineConfig` the
lists are length-checked before parsing, so a refused entry costs one block its
reduction and the mine stays up. A blank value is different: that is often a documented
"disable this" switch.

## Dependencies

`compileOnly` for everything the server provides at runtime — paper-api, WorldGuard,
packetevents, Nexo, Vault, EssentialsX, Treasury, PlaceholderAPI, LuckPerms, Floodgate,
Directions, PlayerNotifications.

Four things are shaded in, not one: `DemocracyLib` (dialogs, DAO annotations and the
`MySQLManager`), `plugin-infrastructure`, `configurate-yaml`, and `cloud-paper` —
which is relocated, because two plugins bundling different Cloud versions must not
fight over one package.

**Check `plugin-infrastructure` before writing a utility.** It is the network's shared
library and is easy to miss: `SchemaMigrator`/`MigrationStep`, `DurationParserUtil`,
`MessageContainer`, `CurrencyFormatter`, `DateFormatter`. Duration parsing in
particular goes there — `DurationUtil` here is formatting only.

Per `paper-plugin.yml`, WorldGuard and packetevents are hard depends. Nine are soft —
PlayerNotifications, Nexo, Vault, Essentials, Directions, floodgate, Treasury,
PlaceholderAPI, LuckPerms — and must be null-checked or feature-gated.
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

`master` is trunk: the CI target, the PR target, and what feature branches come off.

`dev` was the integration branch and is being retired. Anything that still references
it - a stale local checkout, an open PR targeting it - should be repointed at `master`.
