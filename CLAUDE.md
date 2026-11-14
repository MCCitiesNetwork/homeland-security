# HomelandSecurity

Paper 26.3 plugin for DemocracyCraft: police work, investigations, jailing, and
crime-scene clue gameplay. Java only (no Kotlin sources despite the Kotlin plugin
being applied). ~620 source files, plus ~30 test files.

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

`TESTING.md` covers what is automated, what needs a person, and the manual checklist.

`-Xlint:all` is scoped to `compileJava`. Don't introduce new warnings.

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
    so no screen leaves the shared layout.
  - `ShippedConfigTest` — every registered file ships in the jar and reads into its
    type through the plugin's own path; every key a type reads is in the shipped file,
    every shipped key is read, and every shipped key has a comment above it; every
    shipped file is registered. Modelled on Realty's `TaxesConfigTest`: the shipped file
    is now the whole default, so a key it lacks reaches no server at all.
  - `SchemaSnapshotTest` / `MigrationsTest` — the shipped DDL, `src/main/resources/schema/tables.sql`,
    against a checked-in snapshot statement for statement, every table a mapper names against
    the tables it creates; and the migration list against the files it names, the tables those
    files name, and a checksum per file. **Never edit a migration that has shipped.** The
    migrator skips every step at or below the version a database has recorded, so a
    correction reaches new servers and leaves production exactly as it was — which is how
    a broken V2 survived being fixed, and why there is a V4. Add a version instead. Note
    also that table names do not all follow the underscore
    convention: `murder-investigations` has a hyphen, and V2 named the underscore form and
    so matched nothing, while its own test built the wrong name too and passed. `CREATE TABLE IF NOT
    EXISTS` does nothing to an existing table, so changing a table in `tables.sql` needs a
    migration alongside it: a file in `src/main/resources/migrations/` and a
    `MigrationStep` in `HomelandSecuritySchemaMigrator.STEPS`. Migrations run before
    the tables are created, so each one must be safe against a database where the
    table does not exist yet. See `src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md`.
  - `ConventionTest` — permissions declared match permissions checked, every listener
    is registered, and every `Imp` implements an `api` interface.
  - `SoftDependencyLoadingTest` — reads the bytecode of `initIntegrations` and fails if
    it names a class from a plugin that may be absent. `registerPlaceholders()` is a
    separate method for exactly that reason; inlining it compiles cleanly, reads as a
    simplification, and breaks every server without PlaceholderAPI.
- **Database tests** (`database/`) run the migrations, the shipped DDL and the mappers' SQL
  against a real MySQL through Testcontainers, through the production `HomelandDatabase`
  (`fixtures/TestDatabases`). H2 and SQLite both reject what this plugin emits
  (`ENGINE=InnoDB`, `utf8mb4`, backtick quoting), so nothing embedded can stand in.
  They **skip themselves when Docker is not running**, which keeps the suite usable —
  but it means a green local build does not prove the migrations work. CI has Docker.

  If they skip when Docker *is* running, it is the API version: Engine 29 answers 400
  below 1.44 and the client negotiates older. The `test` task pins `api.version` and
  points at the socket; a Gradle test JVM inherits no shell environment.

- **The boot loads by table, never by case.** Each load module makes one mapper call for its
  whole table, joined to the cases being loaded, and groups the rows by case in Java. Production
  had 12,942 murder cases when every module still asked for each case's rows separately: about
  116,000 queries per boot, each one its own scheduler thread. `BootLoadQueryCountIT` counts the
  queries and fails if a load goes back to one per case. A save writes each row in one statement
  (`INSERT ... ON DUPLICATE KEY UPDATE`), never a lookup first, and many rows as a batch.
  Once the cases are read, the other modules' queries run together; their rows are handed to the
  builders afterwards on one thread, in module order, so a builder never sees two writers.

- **Rows are records, filled by name.** MyBatis fills each component of a row record from the
  selected column of the same name, underscores dropped (`attack_x_location` fills
  `attackXLocation`). A column named otherwise is selected `AS` the component's name, as
  `is_self_defence AS self_defence` is; there is no `@ConstructorArgs` anywhere. A component no
  column fills fails the query, naming it. A round-trip test with a distinct value in every column
  is what proves each one reads back.

- **Pick the call by what the work needs** (`HomelandDatabase`). `query` reads in autocommit, so
  several reads are not one snapshot. `update`, `write` and `transaction` are one transaction,
  rolled back whole on failure; their statements return row counts, so a write that decides from
  its count - the property room handing belongings over only when its delete removed a row - uses
  `write`, never a read session. `batch` and `batchTransaction` are the same transaction with the
  writes sent together: use them for many rows, never for a count, since a batched statement
  returns none. A read inside one sends the queued writes first. DDL commits itself in MySQL and
  MariaDB, so `createTables` runs in autocommit. `DatabaseSessionsIT` holds each of these.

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
new AttacksModule(database)                            // needs only the database
new FugitiveStatusModule(getHomelandDatabase())
new InvestigationScannerLocations(this::getHomelandDatabase, getComponentLogger())
```

Choose the form by what the dependency is:

| Dependency | Inject as | Why |
|---|---|---|
| A manager or service already built | the interface | the class becomes constructible with a fake |
| **Any config object** | `Supplier<XConfig>` | `/hs reload` **swaps the instance** |
| Built later than its consumer | `Supplier<Dep>` | preserves today's lazy resolution |
| Scheduler, `NamespacedKey`, task ownership | keep `Plugin` | genuinely needs it |

The `Supplier` distinction is not stylistic. `ConfigManager` reassigns the field on every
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

Cloud 2.0 over Paper's Brigadier, shaded and relocated. `paper-plugin.yml` deliberately
declares **no** `commands:` block — everything registers through `PaperCommandManager`
in `registerCommands()`.

Each command is a record implementing `HomelandSecurityCommandBean`, returning its
`Command` objects from `commands(builder)`. Add one by writing the bean and adding it to
the `List.of(...)` in `registerCommands()`. Custom argument parsers live in
`command/parser/`, and both already catch `RuntimeException` for the case where a
command is used before the config it reads has loaded.

A command that takes no argument and only opens a screen for the player who typed it is a
`ScreenCommand(plugin, literal, permission, description, playersOnlyKey, Menu::open)`, one line in
`registerCommands()`: `/hs calls`, `/hs me`, `/hs settings`, `/hs debts` and `/hs voided` are. The
permission may be `null`. Write a bean of its own only for a command that takes an argument or does something else.

`CommandPlayers` holds what player commands share: online-name suggestions (optionally gated on the
sender or narrowed to prisoners), the players-only sender check, and finding an online player by
name. Nine commands each carried their
own copy of the suggestion before it existed; use it rather than writing a tenth.

A command that takes any player, online, offline or never seen here, resolves the name with
`CommandPlayers.withTarget(plugin, sender, typed, action)`. It runs `action` on the main thread with
the target, tells the sender `common.player-not-found` for a name no account owns, and says nothing to
a player who has gone offline. `PlayerTargetResolver.resolve` asks through `AccountLookups`
(`plugin.getAccountLookups()`), the profile service's internal side, which fails where the published
`ProfileService` answers null: it fails its future when the account lookup could not be made, such as
when the name service is unreachable, or has not answered within `LOOKUP_TIMEOUT` (15 seconds), and
keeps `null` for nobody by that name, so the two read differently. A lookup that could not be made is
never remembered as a miss. A failed lookup says `wanted.resolve-failed`; the overload with a
message key after `typed` names another line, as `/hs record`, `/hs bail`, `/hs sentence` and
`/hs admin wanted` pass `common.player-lookup-failed`. Its `<error>` is `Failures.messageOf`. No command
writes its own resolve and hop, the admin commands included. A command whose target can only be an
online player, as `/hs admin minigame` is, uses `CommandPlayers.onlineOrTell` and looks nothing up.

Who may open the case board is one rule, `CaseBoardMenu.PERMISSIONS`: `detective` or
`investigation.list`. It is the board's `permitted`, Home's Case Board button, and the Cloud permission
of `/hs investigation` (every form), `/hs emergency menu` and `/cases`
(`InvestigationCommand.caseBoardPermission()`). The board's section and find-result screens ask it too.
A command whose gate is any one of several nodes takes `CommandPlayers.anyOf(...)` of the list, and a
screen or Home button streams the same list with `HomelandSecurityPermission.has`. They agree because
they read one list. A screen with siblings under it states its node once, for the siblings, Home and
the command: `WantedBoardMenu.PERMISSION`, `ReplaySettingsMenu.PERMISSION` (the replay screens and
`/hs replay`), `AdminSearchMenu.PERMISSION`,
`OutstandingDebtsMenu.PERMISSION` (`debt.others`, every screen of somebody else's debts and
`/hs debts`), `MyDebtsMenu.PERMISSION` (`debt`, My Debts, Pay All, `/debt` and `/debt pay`),
`PlayerFileMenu.PERMISSION` (`record.criminal.other`, `/hs player`), `DuelChallengeMenu.PERMISSION`
(`duel`, both duel screens, `/duel`, Home and My Status), `SurrenderConfirmMenu.PERMISSION`
(`jail.surrender`, `/surrender`, My Status and the processing room) and `VoidedListMenu.PERMISSION`
(`void.review`, the Voided list and every void screen, `/hs voided`, Home and Admin Search's Voided).
A button that opens one of these screens reads its constant, never the node. A command with one node
writes `.permission(X.getPermission())`, never a string literal. The player file's screens ask
`PlayerFileMenu.mayOpen`: the file, its Cases button and list, and Look Up.

`/hs investigation <case>` and `/hs investigation open <case>` open a case by the case board's rule
and nothing else. `CaseBoardContents.sectionFor(player, case)` is the section the board would put it
in, and `CaseBoardRows.opens(player, section)` is whether its row opens anything. Both commands go
through `CaseScreens.openFromBoardOr(player, plugin, case, Placement.ROOT, otherwise)`, which opens it
as that row would - to claim, to change, or read-only - and runs `otherwise` where the board would open
nothing. An unclaimed case asks a detective whether to claim it, opens read-only for anybody else who
passes the board's gate (`CaseBoardRows.Viewer.reader`), and opens nothing for anybody outside it
(`CaseBoardRows.mayOpen`). So a viewer with only `investigation.list` never sees a claim screen they
could not use. A case the board would not open is refused in chat (`emergency-claim.case-taken` for
another detective's open case, `investigation.not-on-board` otherwise). Their argument is
`InvestigationParser.boardInvestigationParser`, which reads every case, so the refusal can say why, but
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
  when the killing blow was not a player's. A hazard a player put them in the way of is that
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
server tunes, so publishing the formula would make every adjustment a breaking change.

A **fair share** is the damage players dealt or caused in the window, divided by the number
of players behind it. Measured as a share and not a fixed amount, because eight people killing
somebody together are an eighth each and any fixed bar excuses all of them. Caused counts: the
damage of a fall belongs to whoever launched them, so a tap on the way down is not a share of it.

`wasLethal` is stamped by `KillingBlows` when the victim actually dies, and by nothing
else. It used to be guessed at damage time from `health - finalDamage <= 0`, before the
event had finished resolving, so every hit a totem or a later handler saved somebody from
was recorded as having killed them.

`SelfDefenceResolver` is recomputed on load, so the stored `self_defence` column is a
cache. Keep it that way: it was the source of truth once, and every case decided under
a wrong rule kept its wrong answer for good. It takes the same `AttributionRule`, but reads
the window as the longest **lull** between the two players, walked back from the death -
not as a flat cutoff. A punch from somebody who walked away twenty minutes ago still
decides nothing, and a fight that never stopped keeps its opening blow however long it
ran. Cut flat, the opening blow of a 45-second fight fell outside, and whichever blow
followed was read as the start.

Self-defence is judged **per pair**, never per case. The case flag answers for the
killer alone; `wasDefending` asks the same question of any participant, and the
wanted award skips exactly those it clears — A charges B, B runs and charges
C, C kills B: C's point is waived, A's is not. The killer stays on the perpetrator list
either way, because a case opens exactly when blame can name somebody and a self-defence
killing is still a death the police work out.

Defence covers **somebody else** too. `wasDefending` also clears a participant who stepped in
against the deceased while the deceased was attacking a third person: the deceased opened that
exchange, and it was still going when the participant's first blow landed. Players near the
opening blow are told they may step in, and who is told is `SelfDefenceResolver.mayStepIn`, beside
the rule, walking the same exchanges — so the notice cannot promise what the rule will not keep.
The kill limit reads `wasDefending` as well.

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
server's killer still stands where the record cannot say: nothing in it killed them, or a block of
TNT did. `getKiller()` on the event is whoever dealt the killing blow, for what can name only one.

The limit blocks what moves somebody as well as what damages them: a blocked player's fishing rod
pulls nobody and their wind charge throws nobody. A fall somebody is sent on is a killing, so with
only damage blocked a blocked player could go on killing by launching.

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
- **A fall belongs to whoever started it.** A hit on somebody already in the air is its own damage
  and takes nothing over.
- **Being moved by anything else wipes the slate:** a creature's hit, their own wind charge or
  projectile, an ender pearl, a teleport command.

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
- **`HazardBlame` holds no attacks, and is told of each hit by `DamageRecordListener`** in the call
  that writes it to the fight. `HazardBlameListener` sees the pull and the blast, which are not
  damage, and hands them to the recorder to write. One recording path, still.

A wind charge's blast names only its thrower, and so does TNT they lit. `HazardBlameListener` takes
a blast for a wind charge only when that player's wind charge burst on the same tick.

The kill credit on the entity is set as the hazard hurts them, to whoever it was charged to. The
death reads the same charge to find a killer, which is what lets `CrimeScope` see a duel.

Every rule above reads attack-list order as the order the hits were dealt. That is true
at recording time and a lie after a reload — rows come back in engine order, UUID keys
mean no order at all — so `MurderInvestigationDtoBuilder.buildFight` re-sorts by
timestamp, the one place every loaded fight passes through. A verdict recomputed on load
flipping against what the replay shows means that sort has been lost.

## Guns and missed shots

Guns come from WeaponMechanics, whose bullets are not entities: no `ProjectileLaunchEvent`,
no `ProjectileHitEvent`, and a damage event whose damager is the shooter. Without listening
to it a shooting records as a melee hit with an iron hoe. `WeaponMechanicsShotListener`
under `internal/service/integration/firearms/` is the **only** class allowed to import
`me.deecaad`, and it is constructed only inside `registerWeaponMechanics()`, for the same
reason `registerPlaceholders()` is a method of its own.

**There is one recording path.** The listener never records an attack; it stores a
`WeaponHit` in `PendingWeaponHits` and `DamageRecordListener` consumes it when the Bukkit
damage event arrives on the same tick. Recording from a WeaponMechanics event as well
writes two attacks per bullet. A hit read on a later tick is stale and is discarded.

**A miss is judged on where the bullet went, not where it stopped.** `ShotIntent` under
`internal/gameplay/investigation/intent/` projects every player onto the segment from muzzle
to end and keeps those the path passed within the near-miss radius of, ahead of the muzzle,
before the end. Nothing is ray-traced: the end point WeaponMechanics reports is the
line-of-sight check. Arrows are judged the same way, one stretch of flight per tick.

**Nothing about a missed shot runs on the main thread except one tick task.** Event
handlers copy primitives into a `ShotSegment` and submit it to `ShotIntentPipeline`, whose
single worker thread applies the per-shooter cooldown before any geometry and judges
against a `PlayerSnapshot`. `ShotIntentTicker` is the main thread's whole share: drain
results into `MissedShots`, walk the arrows in flight, publish the next snapshot. The
worker never sees an entity. `ShotIntentLoadTest` is the shootout harness; if the main
thread's cost starts scaling with shots instead of players, it fails.

A gun is told from a bow by `Firearms`, which reads the `weaponmechanics:weapon-title`
tag off the stored item bytes, so a case recorded with WeaponMechanics still reads as a
shooting after the plugin is removed. `AttackType.FIREARM` needs a driven clue
(`game-config/driven-clues/casing.yml`) or `MurderCrimeSceneImp.fallbackWeapon` throws.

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
channel only gets it by listing it. Most webhook events ride on a Bukkit event under
`internal/gameplay/event/` fired through an `EventPublisher` at the point the thing happens
(escape, recapture, surrender, bail, custody, kill limit, payout, duel); the detective ones fire
from `InvestigationImp` itself, the way status changes do, so every path - claim, admin, inactivity
drop - is covered and a case loaded from the database, which fills the map directly, fires nothing.

Handlers copy strings off the event and hand the rendered JSON to a `WebhookSender`;
`HttpWebhookSender` is the only thing that talks to Discord, from its own thread, honouring the
rate-limit headers and retrying a 429. Player-typed values go through `DiscordMarkdown.escape`
and every post carries an empty `allowed_mentions`, the Discord form of the unparsed-tag rule.

## Fines and debt

A charge carries a fine the way it carries time: `fine_cents` on `wanted_level_history`, set by the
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
balance cannot cover becomes a row in `fine_debts`, held in memory by `FineDebts` while unsettled.
Treasury is read-only to us and announces nothing when money arrives, so debts are collected by
asking: at the levy, on join, every `collection-interval-seconds` for online debtors, and on
`/debt pay`. Money is `long` cents everywhere (`Cents`) and becomes `BigDecimal` only at Treasury.

**Never twice.** A collection writes its amount to the row (`pending_attempt_cents`) and waits for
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
is erased it writes a `record_voids` row with a snapshot of every charge the preview names
(`record_void_charges`), since the eraser removes those charges from the record and nothing else
would remember them. A void whose erase fails stays `records_erased = false` and is cleared again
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
- **Mark Upheld ends a review.** `record_voids` holds `reviewed_at_epoch_ms` and
  `reviewed_by_unique_identifier`, added by V8. A void with no review time is to review.
  `RecordVoider.uphold` sets both. Like reinstating, it waits for `records_erased`. Only the reviewer
  whose update changed the row is answered with the void; a second is refused `ALREADY_UPHELD`.
- **The Voided list opens on the voids to review, oldest first** (`VoidShowing.OPENING`, which is
  `TO_REVIEW`, sorted by `VoidShowing.OLDEST_FIRST`). Its Showing option, `VoidShowing`, lists the upheld voids, those whose records are not cleared, or all
  of them. Home's Voided button counts the voids to review.
- **Reinstate deletes the void row first and re-files only if that delete removed it**, so two
  reviewers cannot file the same charges twice. Re-filed charges carry today's date and
  `reinstated:<void id>` metadata; a case whose status needed a scene comes back `COLD`. Reinstate
  and delete wait for `records_erased`.
- **Remove Charge is gone.** Void Charge replaced it, and `homelandsecurity.wanted.remove` with it.
  `CriminalRecord.removeCharge` stays in `api/`, and old removal rows still read. A charge filed by
  hand shows the wanted entry screen's `none-text` as its case on the Void Charge screen.
- `charge-voided` names the player, so it is its own webhook event, like `case-suspects-named`.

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
  be imported.

Anything else — a type used once, a type only in a signature, reflection helpers —
gets an import.

## Dialog menus

Every screen is a `NavigableMenu` and builds its own Paper dialog, the way Realty's dialogs are built.
Confirmations are too. `DialogWiringTest` fails on a `MenuDialog` that is not one. The engine is under
`internal/gameplay/engine/ui/dialog/`: `menu/`, `nav/` and `list/`.

**A screen.** A screen implements `render(@Nullable StatusLine status)` and passes `status` to
`MenuDialogs.screen`, which puts it first in the body. `build()` is `render(null)`. A screen holds no
status of its own: the navigator holds the status line of the screen it shows and passes it in. A
screen also gives:

- `reopen()` - itself rebuilt from current state, keeping its page and query. Back calls it.
- `subject()` - what the screen above names on its Back button.
- `isConfirmation()` - true for a screen that only asks to confirm an action.

A screen reads `plugin.getDialogStyle()` once at the top of `render` and passes that `DialogStyle`
to every `MenuDialogs` call. It keeps no `Supplier<DialogStyle>` field just to read it once.
A screen that has to ask for its contents each time it is shown again, as the steps screen, the
wanted board and the wanted list under it do, overrides `reload(player)` and returns `NavigableMenu.Reload.of(plugin, player,
pending)`: the load and how to build the screen from it. `reopen()` stays a plain copy. When Back, a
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
  `HomelandSecurityPermission.AUDIT::has`. The button is left out for a viewer who fails it, and a
  click from a player who fails it by then closes the dialog. Use it for any button whose node the
  screen's `permitted` does not cover, as the player file's actions and the audit buttons do, so the
  build check and the click check are one statement.

Every way into a screen that overrides `permitted` must need at least what it needs. A command whose
Cloud permission is wider says why in chat instead, before it opens anything, as `/debt` does for a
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
- `Opening.then(pending)` - what loaded leads to another load, such as a typed name found whose file
  is still to be read. The player stays on the same loading screen until `pending` is in, and its
  opening lands where the first was to.

`Placement` is `ROOT`, `ON_TOP` or `REPLACE`, so a screen has one opener and the caller picks where it
goes. A future that is already complete opens at once. Otherwise the loading screen (`LoadingScreen`,
with the style's `loading-title` and `loading-text`) goes up on top of the screen the player is on, or
as a new root for `ROOT`. If the player has left the loading screen by then, the result is dropped.

A refusal, a load that fails, a `build` that throws and a `null` opening all land in one place: on the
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
`StatusLine.ok` in the success colour, `StatusLine.error` in the error colour. It closes the dialog
when nothing is left. Only an action that puts the player in the world closes the dialog: the crime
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
outcome is logged at info as not shown, never sent to chat. A `null` outcome with the loading screen
still up closes the dialog. The loading screen `show` and a reload put up keeps its Back.

A confirmation leaves out a button that can no longer act by overriding
`ConfirmScreen.canAct(viewer)`, and says why with `whyNot(viewer)`, a red line in the button's place
that the screen shows even on its first build (once, when a refusal's line already says it). Claim
asks `CaseClaim.refusal`, the checks the click makes, in its order: the case gone or taken, a viewer
who is not a detective, one already on the case or at their case limit; the line is the refusal's own
message key. The incoming duel's Accept goes once the challenge has gone or the challenger is offline
(its exit then reads Close, not Decline). Surrender's goes once the player has left the room or can no
longer turn themselves in, the two refusals its click gives. A confirmation is drawn for its viewer:
`ConfirmScreen` shows through `showTo`. Its `render(status)` draws it for nobody in particular, with the
button offered; the click still checks. `exit(style, offered)` is told whether the button is there.

`MenuNavigator.completeOnto(player, status, match)` lands on the nearest screen on the trail that
`match` accepts instead. `match` is a `Predicate<? super NavigableMenu>`, such as
`CaseAdminMenu.class::isInstance`. `status` may be `null`, to go back to the screen with no line. When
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

A caller that knows the player may not see the fallback passes `null` for `ifAbsent`, so nothing is
loaded only to be thrown away: `afterLeaving` asks `CaseBoardMenu.mayOpen`, Open File
`PlayerFileMenu.mayOpen`. Deleting, solving and dropping a case all land by `CaseScreens.afterLeaving`
(solve and drop through `CaseScreens.leaveCase`), which reads the trail with `MenuNavigator.onTrail`.
That passes over a confirmation and the loading screen (`NavigableMenu.isStandIn`), since a delete asks
while its loading screen is up and the confirmation is put back before the result lands:
the case board when it is there, else the nearest screen that is not a `SingleCaseScreen` of that case
(the admin search results, a player file's cases, the audit), else a fresh board for a player who may
see one, else the trail. A screen about one case implements `SingleCaseScreen`, so no landing after
leaving a case shows it again, and a staff trail is kept.

**Confirmations** extend `ConfirmScreen`, built with `super(plugin)`; the style is
`plugin.getDialogStyle()`. The subclass gives the area, the subject, the details, the button's role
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

Build no `Outcome` with `new`; use these five. `outcome.now()` is the outcome as `act`'s result, for
an action decided without waiting.

`act`'s future may complete off the main thread. To go on from a result there, write
`future.thenApplyAsync(result -> ..., mainThread(player))`. `mainThread(player)` is the base's
executor for the main thread, and it drops the task when the player has gone offline. Never write
`task -> MenuNavigator.onMain(...)` by hand.

An action that fails is an `Outcome` too, never a chat line. A claim that is refused is
`Outcome.done` with the reason, so it shows on the list the claim was opened from, rebuilt, since no
refusal can change by clicking again: `CaseClaim.attempt` returns a `CaseClaim.Result`, either
`Claimed` or `Refused` with a message key, and `ClaimCaseConfirmMenu` maps it. With nothing under the
confirmation - a body's claim, or `/hs investigation open <case>` - the confirmation itself shows again
under the reason, without Claim, since `canAct` asks the same checks. The corpse path claims with `ClaimCaseConfirmMenu.forCase(plugin, investigation, afterClaim)`,
which starts the clue search and returns `null`. The wanted form completes its outcome from the save,
so a failed save shows on the form in red, not as a chat line after a green "filed". A message key
shown on screen is read with `Messages.withoutPrefix`, since a status line carries no chat prefix.

Each gate has one place:

- A permission that went while the screen sat open is `permitted`'s. It closes the dialog.
- State that went stale (the case left play, nothing is owed, the void was reinstated) is an
  `Outcome` from `act`. A shared check returns `Optional<Outcome>`, as `CaseAdminMenu.stale` and
  `VoidReview.stale` do, and `act` returns it with `.now()`.
- `act` returns `null` only when the action has put the player in the world. It never navigates
  itself.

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
screen, which has no exit and cannot be closed with Escape. A
`null` entry in the body, inputs or buttons is left out. A body line is `MenuDialogs.text(style,
component)`, and a typed value is read with `MenuDialogs.typed(response, key)`.

- **The exit slot** holds Back, Cancel or Close, never a grid button. `MenuDialogs.backExit(style,
  viewer)` is Back, named after the screen under it (`« Back to Suspects`), or Close on a root.
  `backExit(style, viewer, parent)` reads `« Back to <parent>` on a screen opened by a command, and
  opens `parent` as a new root. `MenuDialogs.cancelExit(style)` is a confirmation's Cancel. A screen
  carries its own exit label only where it truly differs, as Surrender's "Not yet" does.
- **The title** is `Breadcrumb.title(style, area, subject)`: the area in bold server blue, then `»`,
  then the subject. A screen about a case or a player names it in the area: `CASE F524-367B »
  Suspects`, `PLAYER Steve » Debts`.
- **Buttons are made only by `MenuDialogs.button(style, role, label, tooltip, handler)`**, or its
  overload with `viewer, may` before the handler for a button gated on a node of its own (see The
  permission gate). The handler is attached to the button, so it can never be left without one. It is
  a `ClickHandler`, given the `Player` who clicked and the response. A `null` label gives a `null`
  button. The `ButtonRole` sets the label's colour, never the label:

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
  its label, value and key colours, and status lines their success and error colours. A changed
  default ships under a new key, since a server keeps the value its file already has. Each
  `StyleColour` carries its yml key and shipped hex. It is
  `DialogStyle`, read through `Supplier<DialogStyle>` (`plugin::getDialogStyle`), since `/hs reload`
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
  `plugin.getVoidHeadingConfig()`) holds the kind of a void and the filed-by-hand text. The Voided
  list, the void review screen and the Reinstate confirmation use it. Reinstate words the kind itself,
  in its own yml.
- `Actors.identifier(sender)` is how a staff member or the console is written into the audit trail:
  `player:<name>` or `admin:console`. Every screen, command and service that records who acted calls
  it. Do not write another copy.
- `DebtPlaceholders.owedBy(plugin, playerId)` is what a player owes, in cents, and 0 when fines are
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
and the screen shows it with `PlayerNames.displayName(id, names.get(id))`. A government's name is
`FineCollectionService.displayName`: null for a government Treasury has no account or no name for, and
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
...)`, where `target` is null for a name no account owns. The loading screen shows while Mojang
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
An input has a label and nothing else; Paper's dialog inputs have no help text. A short
format hint goes in the label, in grey. Anything longer is a plain sentence in the body above the
inputs. A missing or malformed value shows the form again with what was typed and a red status line
naming the field and the fix: `MenuNavigator.replace(player, form, StatusLine.error(...))`, or
`Outcome.refused` from a `ConfirmScreen`. A save that fails after the form was accepted shows the
same way, in red on the form.

**Typed amounts.** `TypedAmounts.duration` reads a length of time from one text box, through
plugin-infrastructure's `DurationParserUtil` (`30m`, `2h`, `1d`). `TypedAmounts.wholeDollarsAsCents`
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

- **Leave the button out: pass `null` in its place.** Use when the action does not apply to this
  player or this case at all, and the reason is already visible on screen. The method that builds the
  button returns `@Nullable MenuButton`.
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

A person still has to look at each screen in game. TESTING.md has the checklist.

## Configuration

Everything ships in the jar, under `src/main/resources/`: `config.yml`, `messages.yml`,
`paper-plugin.yml`, `migrations/`, and the tunable gameplay files under `game-config/` (menus,
clues, jailing, investigation lifecycle, notifications). There is no `plugin.yml`;
`paper-plugin.yml` is the Paper-native one and gets `${version}` expanded at build time by
`processResources`.

Configs are read the way Realty reads them: Sponge Configurate, no code generation.

- A file maps onto a `@ConfigSerializable` **record** with a `@Setting("key")` component per key.
  A default or a floor goes in the compact constructor, so the component already holds the value
  the plugin uses, and callers read the accessor (`config.projectileSpeedBlocksPerSecond()`). A
  plain data config is the record itself.
- Where the class the plugin uses needs a logger to report a refused entry, holds state derived
  from the file, or is a dialog view bound to per-use placeholders, the record is named `XSettings`
  and the class is built from it - `registerTransform(..., JailMineSettings.class, s -> new
  JailMineConfig(s, logger), ...)` - the way Realty builds `RealtyTags` from `RegionTagSettings`.
- Register it in `registerConfigs()`. `ConfigManager` loads every registration off the main thread
  at boot and on `/hs reload`. `ConfigYaml.loader()` is the only loader builder; build no other.

`BundledYaml` keeps an operator's files in step with the jar. A missing file is copied out of the
jar byte for byte. A key the shipped file has and the operator's lacks is **inserted as text** with
the comment above it, by `YamlKeyInserter`, and a file missing nothing is never written. Never
save a file back through Configurate: its YAML loader reads with comments switched off, so a save
strips every comment in the file. Only an **absent** key is filled - Configurate's `mergeFrom`
also fills a blank string or an empty list, and blank is how a template is switched off, so it is
not used. A reference copy of each shipped file is rewritten under `defaults/` on every load. A
folder read by listing it (`driven-clues/`) is given each shipped file once and remembers it, so a
file an operator deletes stays deleted.

Player-visible strings and numbers belong in config, not in Java. Recent work has
consistently moved hardcoded values out into `game-config/`.

Three rules, each learned the hard way:

**The comment in the shipped file is the documentation.** It is the only copy - Java carries none -
and it reaches every server, fresh or upgraded, together with its key. When the code a comment
describes changes, change the comment. `ShippedConfigTest` refuses a shipped key without one.

**A key the record reads must ship.** An operator's file is given exactly the keys the shipped file
has, so a key the record reads that the shipped file lacks reaches no server and reads as zero or
null forever. `ShippedConfigTest` checks both directions.

**Refuse a malformed value; never guess at it.** A value that is wrong but still works
stays wrong forever, because nothing forces anyone to look at it. Skip the entry, and
make the warning name the fix (`Write '30s' for seconds or '30m' for minutes`) rather
than only saying it is invalid. Check the blast radius first — in `JailMineConfig` the
lists are length-checked before parsing, so a refused entry costs one block its
reduction and the mine stays up. A blank value is different: that is often a documented
"disable this" switch.
`ConfigMapping` does this for every file on type errors: a value that cannot be read as its type is
replaced by the shipped value for that one key, with a warning that names the key, the value and
the shipped value in use.

## Dependencies

`compileOnly` for everything the server provides at runtime — paper-api, WorldGuard,
packetevents, Nexo, Vault, EssentialsX, Treasury, PlaceholderAPI, LuckPerms, Floodgate,
Directions, PlayerNotifications, Namebook.

Shaded in: `plugin-infrastructure`, `configurate-yaml`, `cloud-paper`, `mybatis` and `pathetic`.
Cloud, Configurate and MyBatis are relocated, as Realty relocates them: this plugin joins other plugins'
classpaths, and two plugins bundling different versions must not fight over one package.

**Check `plugin-infrastructure` before writing a utility.** It is the network's shared
library and is easy to miss: `SchemaMigrator`/`MigrationStep`, `DurationParserUtil`,
`MessageContainer`, `CurrencyFormatter`, `DateFormatter`. Duration parsing in
particular goes there — `DurationUtil` here is formatting only.

Per `paper-plugin.yml`, WorldGuard and packetevents are hard depends. Twelve are soft —
PlayerNotifications, Nexo, Vault, Essentials, Directions, floodgate, Namebook, Treasury,
PlaceholderAPI, LuckPerms, WeaponMechanics, MechanicsCore — and must be null-checked or
feature-gated.

Names and skins go through `ProfileService`; the plugin's own callers that must tell an unreachable
name service from nobody by that name use `AccountLookups` (`plugin.getAccountLookups()`), which the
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

`master` is trunk: the CI target, the PR target, and what feature branches come off.

`dev` was the integration branch and is being retired. Anything that still references
it - a stale local checkout, an open PR targeting it - should be repointed at `master`.
