# HomelandSecurity

[![wakatime](https://wakatime.com/badge/user/5ae9efd4-fd6c-4bd2-be4f-597085021e3e/project/b2aba345-3577-44de-b390-690b5b4deab6.svg)](https://wakatime.com/badge/user/5ae9efd4-fd6c-4bd2-be4f-597085021e3e/project/b2aba345-3577-44de-b390-690b5b4deab6)

HomelandSecurity is a Paper 26.3 plugin built for the DemocracyCraft network. It turns police roleplay into one connected gameplay loop — investigations, crime-scene clue hunting, arrests, jailing — where each system feeds the next instead of running as an isolated minigame. The investigation framework underneath is type-agnostic: cases, detectives, guided steps, scenes and progression are shared machinery, and murder is the investigation type shipped today, with room for more types to plug into the same loop.

Player-facing text and numbers live in YAML, not in code: menus, sounds, awards, timings and thresholds are all tuned from `game-config/`. The physical spaces the plugin plays out in — crime scenes, processing rooms, jails and their mines — are WorldGuard regions.

## The gameplay loop

Every investigation type shares the same skeleton: a crime is reported, the report lands on the case board, a detective claims it, guided steps walk them through the casework, progress unlocks the case sections, and solving it hands the perpetrator to the enforcement side — wanted points, arrest, processing, jail. What changes per type is the crime itself and the evidence it leaves behind.

The murder loop, as the type shipped today: the victim leaves a corpse and a crime scene forms around it; the death is reported with `/911` — by anyone aiming at the body, or by the victim themselves within a short window after respawning. The report lands on the case board (`/cases`), where a detective claims it and works the case through guided steps: visit the scene, brush buried clues out of the ground in the capture minigame, then analyze the collected evidence at a scanner. Solving the case adds wanted points to the perpetrator, and the police take over — cuff the suspect and walk them (no teleports; a compass GPS guides you) to a processing room, where they are sentenced to jail. From there the sentence is served out, mined down in the jail mine, paid off as bail — or cut short by an escape, which makes the prisoner a fugitive until recapture.

Murder → corpse and crime scene → `/911` report → detective claims via `/cases` → visit scene → brush clues → scan evidence → case solved → wanted points → cuff → processing room → jail sentence → served / mined down / bailed / escape and recapture.

## Systems at a glance

**Emergency reporting** — `/911` while aiming at a corpse files an emergency report; a victim who has already respawned gets a short self-report window in which `/911` still works with no body in sight. Unclaimed reports land on the `/cases` board, where a detective claims one and the investigation begins.

**Investigation framework** — A case runs reported → open → solved/cold, whatever its type. Assignment is per detective: each assigned detective earns their own progress, which unlocks the clue, suspect and other case sections for them individually, and inactivity rules release stale cases back to the board. Murder is the type shipped today — its cases are assembled from the actual fight that killed the victim — and new types plug into the same lifecycle, board, steps and progression.

**Detective steps** — Every investigation carries a guided step sequence — visit the scene, search it, analyze the evidence, close the case — shown on a persistent action bar (`/hs steps on|off`, pin one case with `/hs steps set`). Each step knows its own completion, so the bar advances by itself; location steps also start a Directions guide that points the detective to the spot.

**Crime scenes and clues** — When a corpse is reported, a scene spawns around it with a packet-drawn border. Clues are derived from the actual fight — the weapons used — and buried in the scene as brushable blocks disguised as the blocks they replaced; the corpse itself is a clue, examined at the body.

**Clue-capture minigame** — Searching the scene is a timed brushing minigame: the suspicious blocks are masked for everyone by packets, and brushing them out collects the clue items. Admins can pause, resume, cancel or force a win or loss with `/hs admin minigame`; cancellation restores the world. Brushing only collects — analysis is a separate act: the clue item is taken to a scanner, which consumes it and pays its share of the analysis award.

**Forensic tools** — `/hs tool` gives the toolset: magnifying glass, the investigation scanner with its analysis menus, handcuffs with leash physics and sneak-to-escape rolls, baton, taser and pepper spray. Scanning consumes the physical evidence item and pays its share of the analysis award; evidence from closed cases is refused.

**Wanted system** — Wanted points arrive automatically when a case is solved (`wanted-level-per-solved-case`) or are filed by hand with `/wanted create` — reason, victim and a points slider. `/wanted` gives police the wanted list: every player above zero, highest first, with click-through to each player's per-change history and its reasons. Levels are cleared by serving the sentence — release zeroes the wanted level.

**Arrest and processing** — Cuffing puts the suspect on a three-zone leash — slack, taut, spring pull with a capped speed — and they can attempt escapes by sneaking, on a configurable chance and cooldown. There is no teleport anywhere in the arrest: the suspect is walked to a processing room, with `/hs processing` running a compass GPS in the action bar, and arrival is the trigger — processing starts, the suspect can no longer teleport out, and the jailing menu opens for the officer with an auto-reason and a suggested sentence built from the outstanding wanted entries. Disconnecting in custody achieves nothing: the officer gets the same menu and sentences the wanted suspect in absentia, served from their next login.

**Jailing** — The sentence model is time-served: the clock only runs while the prisoner is online and not a fugitive, and everything that shortens it — mining configured blocks in the jail mine, bail, admin edits — goes through one write path, with zero releasing the prisoner to the configured release point. Teleport escapes are blocked per cause (staff bypass is audited); walking out starts a grace countdown before the prisoner is flagged a fugitive, pausing the clock until recapture routes them into the solitary-confinement cell bound to their jail.

**Bail** — The price is never stored: it is computed at the moment of payment from the sentence actually remaining — a configurable rate per minute, floored to a minimum (`bail-config.yml`). `/hs bail` pays your own; `/hs bail <player>` pays somebody else's, including offline prisoners. Charges go through Vault — without an economy every charge is refused — and a paid-out sentence releases through the same flow as any other release.

**Records** — `/hs record <police|criminal>` opens your own police or criminal record; separate permissions gate opening somebody else's. The record menus gather a player's history — jail sentences, wanted entries and the investigations they were involved in — and every dialog is configurable under `menu-config/record/`.

**Notifications** — Player-facing notifications are MiniMessage templates, grouped by audience into detective, jail, tool and victim sets under `notification-config/`; a blank template disables that surface. When the network's PlayerNotifications plugin is present, offline recipients get their messages through its inbox; otherwise they fall back to EssentialsX mail.

**Region infrastructure** — The plugin registers custom WorldGuard flags at boot (the one thing `/hs reload` cannot redo) that mark regions as jails, jail mines, solitary confinement and processing rooms; the flag names come from `police-regions-config.yml`. Regions anchor the physical gameplay: walking a cuffed suspect into a processing region starts processing, leaving the police region turns a prisoner into a fugitive, recapture sends them to the solitary region bound to their jail, and the compass guide steers officers toward a room's region center.

## Requirements

HomelandSecurity runs on Paper 26.3 with a Java 25 runtime, and needs a MySQL database.

Two plugins are hard dependencies — HomelandSecurity refuses to run without them. The rest are
optional; each one degrades cleanly when absent:

| Dependency | Required | Without it |
|---|---|---|
| WorldGuard | Yes | The plugin does not run. Jails, mines, processing rooms and crime scenes are all regions. |
| packetevents | Yes | The plugin does not run. |
| Vault | No | Bail payments are refused — there is no economy to charge. |
| Essentials | No | Notifications to offline players are dropped instead of delivered as mail. |
| PlayerNotifications | No | No notification inbox; notifications fall back to Essentials mail. |
| Nexo | No | Tool items use plain Minecraft models instead of custom ones. |
| Directions | No | No guidance arrows or boss bar; guidance requests are ignored with a single console warning. |

## Installation

1. Drop the HomelandSecurity jar into `plugins/`, together with WorldGuard and packetevents.
   Add any of the optional dependencies you want the extra features from.
2. Boot the server once. The plugin copies `config.yml`, `messages.yml` and the full
   `game-config/` tree — 84 YAML files across 12 folders — out of its jar into its data
   folder, each exactly as shipped with every setting documented above it. A read-only reference
   copy of every file is kept under `defaults/`.
3. Point `config.yml` at your MySQL database — a database is required, there is no flat-file
   fallback — and tune the gameplay configs; the configuration section below maps the folders.
4. Flag your police regions in WorldGuard: the jail, the processing room, the jail mine and
   solitary confinement. The flags are registered by the plugin at boot; their names are set in
   `game-config/police-regions-config.yml`.
5. Run `/hs reload` to pick up your edits. Everything reloads except WorldGuard flag
   registration, which is boot-only.

## Commands and permissions

The root command is `/homelandsecurity`, alias `/hs`. Three shortcut roots exist for the commands
players and officers reach for constantly:

| Shortcut | Same as | Purpose |
|---|---|---|
| `/911` | `/hs emergency submit` | File an emergency report while aiming at a corpse. |
| `/cases` | `/hs emergency menu` | The unclaimed-cases menu for detectives. |
| `/wanted` | `/hs wanted` | The wanted list; `/wanted create <player>` opens the manual wanted-entry dialog. |

Player-facing subcommands of `/hs`:

| Command | What it does |
|---|---|
| `/hs help` | Lists the subcommands you can use. |
| `/hs reload` | Reloads every config file (WorldGuard flag registration stays boot-only). |
| `/hs tool` | Gives a tool item — handcuffs, baton, taser, pepper spray, magnifying glass, scanner. |
| `/hs record <police\|criminal> [player]` | Opens a police or criminal record, your own or somebody else's. |
| `/hs sentence [player]` | Shows an active jail sentence. |
| `/hs bail [player]` | Opens the bail dialog; paying somebody else's bail works on offline players. |
| `/hs processing` | Opens the processing-room list, nearest first, with a compass guide; `gps off` stops the guide. |
| `/hs steps on\|off\|set` | The detective step action bar: show it, hide it, or pin it to one of your investigations. |
| `/hs wanted` | The wanted list and `create` for manual entries — same as `/wanted`. |
| `/hs investigation list\|open <case>` | Opens the investigation list, or one case directly. |
| `/hs emergency submit\|list\|menu\|view` | The emergency-report module behind `/911` and `/cases`. |

The staff tree lives under `/hs admin`: `investigation status|progress|detective|delete` forces
statuses, edits detective progress and assignments, and deletes cases; `minigame
list|pause|resume|cancel|win|lose` controls running minigames; `wanted <player>
add|delete|clear` files a charge by hand, deletes one, or clears a wanted level; `scanner add|remove` manages evidence scanner locations; `config <name>`
syntax-checks any config and previews its values with MiniMessage parsed; and `jail <player>`,
`release <player>` and `sentence <player> add|reduce|set <duration>` jail, release and rewrite
sentences outside the normal arrest flow.

### Permissions

Everything defaults to op except six player-facing nodes: viewing your own records and sentence,
paying your own bail, and sending emergency reports.

| Node | Default | Grants |
|---|---|---|
| `homelandsecurity.reload` | op | Reloading the configuration |
| `homelandsecurity.tool` / `.tool.give` | op | Using the tool command / giving tools to others |
| `homelandsecurity.record.police.self` / `.criminal.self` | true | Viewing your own police / criminal record |
| `homelandsecurity.record.police.other` / `.criminal.other` | op | Viewing other players' records |
| `homelandsecurity.investigation.list` | op | The case board (`/cases`, `/hs investigation`), as `detective` also gives |
| `homelandsecurity.investigation.active.all` / `.closed.all` | op | Seeing other detectives' open / closed cases on the board |
| `homelandsecurity.investigation.override` | op | Opening any case regardless of assignment |
| `homelandsecurity.investigation.status` | op | Forcing investigation statuses |
| `homelandsecurity.detective` / `homelandsecurity.officer` | op | The detective / officer role |
| `homelandsecurity.police.jail` | op | Jailing a cuffed suspect with wanted points (`admin.tools` also may) |
| `homelandsecurity.jail.sentence.self` | true | Viewing your own sentence |
| `homelandsecurity.jail.bail.self` / `.jail.bail` | true / op | Paying your own / anybody's bail |
| `homelandsecurity.jail.exit.bypass` | op | Teleporting past the jail escape blocks (audited in console) |
| `homelandsecurity.jail.processing.gps` | op | The processing-room compass guide |
| `homelandsecurity.wanted.view` / `.wanted.create` | op | The wanted list / filing manual wanted entries (independent nodes) |
| `homelandsecurity.emergency.send` | true | Sending emergency reports |
| `homelandsecurity.emergency.view` | op | Opening the Emergency Calls list and reading one report (claiming needs `detective`) |
| `homelandsecurity.admin.tools` / `.admin.scanner.manage` / `.admin.jail` | op | The admin tree / scanner locations / direct jail, release and sentence edits |

Some gameplay is gated by permission rather than by command: `detective` marks who can claim
cases and brush protected crime-scene blocks, `officer` marks who the combat tools obey,
`police.jail` (or `admin.tools`) is checked whenever somebody opens or sends the jailing form, and `jail.exit.bypass`
lets staff extract a prisoner through otherwise-blocked teleports, logged to console every time.

## Configuration

`config.yml` holds the MySQL connection and core toggles. Everything gameplay-related lives in
`game-config/` inside the plugin's data folder — player-visible text, sounds, timings, awards and
thresholds are all YAML, not code:

| Folder | What lives there |
|---|---|
| `game-config/*.yml` | The gameplay systems: jailing, bail, wanted, investigation lifecycle, progress, steps, crime scenes, minigames. |
| `clue-collector/` | Evidence collection rules. |
| `driven-clues/` | One file per data-driven clue definition. |
| `menu-config/` | One file per dialog: the shared `dialog-style.yml` and the smaller screens at the top, the rest in `investigation/`, `record/`, `jail/` and `replay/`. |
| `notification-config/` | Chat and action bar notification templates, one file per audience. |
| `tool-configs/` | One file per tool — handcuffs, taser, and the rest. |

`/hs reload` hot-reloads every config except WorldGuard flag registration. `/hs admin config
<name>` shows what the plugin actually loaded, MiniMessage parsed — the fastest way to check an
edit landed.

The plugin never writes your files after it first copies them. A setting a new version adds, and
your copy lacks, is used from the shipped file, and the console names each one once per file. The
plugin rewrites `defaults/` on every boot and reload, so `diff defaults/x.yml x.yml` shows what a
version added, with the comment that explains it. A value that cannot be read — a word where a
number goes — is replaced by the shipped value for that key alone, and the console names it.

A reload is all or nothing. If one file cannot be read, `/hs reload` changes nothing and names the
file and the reason. At boot, an unreadable `config.yml`, `messages.yml` or
`police-regions-config.yml` stops the plugin from starting, with one console line naming the file.

Every file documents itself: the comment above each key states what it does and which
placeholders its MiniMessage template accepts. A blank template disables its surface — a menu
line, a notification, an action bar — rather than erroring, and stays blank across upgrades.

## Building from source

Always go through the Gradle wrapper: the build auto-provisions a Java 25 toolchain into `~/.gradle/jdks`, so a machine JDK 21 is fine.

- `./gradlew build` — compiles and produces the shaded jar, `platform/paper-plugin/build/libs/HomelandSecurity-<version>.jar` (`build` depends on `shadowJar`).
- `./gradlew compileJava` — the fastest correctness check while iterating.
- `./gradlew runServer` — boots a real Paper 26.3 server against `run/`.

`./gradlew build` also runs the test suite; `TESTING.md` covers what it does and does not reach. `-Xlint:all` is on for `compileJava`, so don't introduce new warnings.

## Using the API

Another plugin compiles against the api module, published as
`com.minecraftcitiesnetwork:homelandsecurity-api` on `https://maven.minecraftcitiesnetwork.com/releases`
(snapshots under `/snapshots`). Its classes are inside the HomelandSecurity jar on the server, so
declare it `compileOnly` and never shade it. Name `HomelandSecurity` as a dependency, or a soft
dependency, in your own plugin's descriptor, so its classes are there when yours load.
Its types are under `com.minecraftcitiesnetwork.homelandsecurity.api`.

```kotlin
repositories {
    mavenCentral()
    maven("https://maven.minecraftcitiesnetwork.com/releases")
    // Gradle does not read repositories from a POM, so these come along with the api's own dependencies.
    maven("https://repo.papermc.io/repository/maven-public/") // paper-api
    maven("https://maven.enginehub.org/repo/")                 // WorldGuard
    maven("https://repo.codemc.io/repository/maven-releases/") // packetevents
}

dependencies {
    compileOnly("com.minecraftcitiesnetwork:homelandsecurity-api:2.0.0")
}
```

The POM lists paper-api, WorldGuard, packetevents and `org.jetbrains:annotations` at `compile`
scope, because the api's signatures name their types. A Gradle build reads the module metadata
and keeps them compile-only. A Maven build should declare the api `provided`, which keeps its
dependencies out of the runtime classpath too.

The api is a service. HomelandSecurity registers it when it has finished starting: after its
configs, its database and every manager it hands out exist. That is a few ticks after the server
starts ticking, so the service is absent while HomelandSecurity starts, absent if it failed to
start, and gone once it is disabled. A server that runs without its database
(`mysql.enabled: false` in `config.yml`) has no records, so it never registers the api. Do not
look it up once in your own `onEnable`. Look it up where you use it:

```java
import com.minecraftcitiesnetwork.homelandsecurity.api.HomelandSecurityApi;

HomelandSecurityApi api = Bukkit.getServicesManager().load(HomelandSecurityApi.class);
if (api == null) {
    return; // not installed, still starting, or it failed to start
}
api.jailingManager().getActiveSentence(playerId);
```

Or listen for Bukkit's `ServiceRegisterEvent`, which the server fires when the service is
registered. Every getter is safe to call once the service is there.

## Project layout

The build is three Gradle modules, and dependencies run one way: `platform/paper-plugin` to `core` to `api`. Each keeps its sources under `src/main/java/com/minecraftcitiesnetwork/homelandsecurity/`, the package `com.minecraftcitiesnetwork.homelandsecurity`; the plugin class itself is `com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity`. The `api` module holds the `api/` package: interfaces and value types, the contract other plugins compile against, published as `com.minecraftcitiesnetwork:homelandsecurity-api`. Another plugin asks the server's services for `HomelandSecurityApi` once HomelandSecurity has finished starting (see Using the API). `core` holds persistence and rules: the database, the schema and its migrations, and what decides blame, records and debts. `platform/paper-plugin` is the plugin itself, with every config file and every test. Everything else is packaged by feature, not by layer, in `core` and the plugin alike: a feature's command, listeners, screens, settings, mapper and rules share its package (`investigation`, `jail`, `record`, `fine`, `replay`...), and what no one feature owns has a package of its own (`dialog`, `command`, `config`, `database`, `text`, `util`). The api takes the same feature names under `api.`. An implementation of an `api` interface outside the api carries an `Imp` suffix (`InvestigationManager` → `InvestigationManagerImp`); around a hundred classes follow the convention. Nothing in the api itself is named `Imp`: a value the api publishes is a record named for what it is (`LocationDto`, `JailHistoryDto`), or a class named `Recorded...` or `Simple...` beside its interface (`RecordedWeaponAttack`, `SimpleDescribable`).

Player-visible strings and numbers belong in config, not in Java. Menus, messages, sounds, timings and thresholds are all read from the YAML under `game-config/`, and new features are expected to ship their tunables there from the start.

Commands are built on Paper's own Brigadier API; no command library is shaded into the jar.

Menus are Paper dialogs: each screen is a `NavigableMenu` built with `MenuDialogs`, with one hard rule: an unavailable action is never a button that fails into chat — it is either hidden outright or rendered obfuscated with a dialog explaining why.

## Licence

HomelandSecurity is released under the MIT licence. See `LICENSE`.
