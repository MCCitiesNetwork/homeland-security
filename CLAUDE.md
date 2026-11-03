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

`-Xlint:all` is scoped to `compileJava`. No `-A` processor options are passed: DemocracyLib's
processor declares none, so javac only warns that nobody recognised them.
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
  - `ShippedConfigTest` — every registered file ships in the jar and reads into its
    type through the plugin's own path; every key a type reads is in the shipped file,
    every shipped key is read, and every shipped key has a comment above it; every
    shipped file is registered. Modelled on Realty's `TaxesConfigTest`: the shipped file
    is now the whole default, so a key it lacks reaches no server at all.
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
    is registered, every `Imp` implements an `api` interface, and nothing uses
    DemocracyLib's config annotations (see Configuration).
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
  below 1.44 and the client negotiates older. The `test` task pins `api.version` and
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

## Commands

Cloud 2.0 over Paper's Brigadier, shaded and relocated. `paper-plugin.yml` deliberately
declares **no** `commands:` block — everything registers through `PaperCommandManager`
in `registerCommands()`.

Each command is a record implementing `HomelandSecurityCommandBean`, returning its
`Command` objects from `commands(builder)`. Add one by writing the bean and adding it to
the `List.of(...)` in `registerCommands()`. Custom argument parsers live in
`command/parser/`, and both already catch `RuntimeException` for the case where a
command is used before the config it reads has loaded.

`CommandPlayers` holds what player commands share: online-name suggestions (optionally gated on the
sender or narrowed to prisoners), the players-only sender check, and finding an online player by
name. Nine commands each carried their
own copy of the suggestion before it existed; use it rather than writing a tenth.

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
Directions, PlayerNotifications.

Four things are shaded in, not one: `DemocracyLib` (dialogs, DAO annotations and the
`MySQLManager`), `plugin-infrastructure`, `configurate-yaml`, and `cloud-paper`. Cloud and
Configurate are relocated, as Realty relocates them: this plugin joins other plugins'
classpaths, and two plugins bundling different versions must not fight over one package.

**Check `plugin-infrastructure` before writing a utility.** It is the network's shared
library and is easy to miss: `SchemaMigrator`/`MigrationStep`, `DurationParserUtil`,
`MessageContainer`, `CurrencyFormatter`, `DateFormatter`. Duration parsing in
particular goes there — `DurationUtil` here is formatting only.

Per `paper-plugin.yml`, WorldGuard and packetevents are hard depends. Eleven are soft —
PlayerNotifications, Nexo, Vault, Essentials, Directions, floodgate, Treasury,
PlaceholderAPI, LuckPerms, WeaponMechanics, MechanicsCore — and must be null-checked or
feature-gated.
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
