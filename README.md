# HomelandSecurity

Police roleplay for DemocracyCraft, as a Paper 26.3 plugin. A killing leaves a body and a crime scene.
Detectives work the case, the case names a suspect, and police arrest, process and jail them. Each step
feeds the next.

Murder is the one case type today. Cases, detectives, steps and progress are shared machinery, so
other crime types can plug into the same loop.

Menus, messages, sounds, timings, awards and fines are all YAML. Crime scenes, processing rooms, jails
and mines are WorldGuard regions.

## How a case plays out

1. **A player dies.** The plugin has recorded the fight, so it opens a case from what happened. It
   names suspects by how much of the damage each one dealt, not by who landed the last hit, and it
   clears anyone who was defending themselves or someone else. Deaths in a duel, in a place that makes
   no case, or of a player who consented open nothing.
2. **The death is reported.** A body gets a crime scene with a packet-drawn border. Anyone can file the
   report with `/911` while looking at the body, and the victim can file it themselves right after
   respawning. The report goes onto the case board (`/cases`).
3. **A detective claims it** and follows the steps bar: visit the scene, search it, analyse the
   evidence, close the case. Clues come from the fight itself, such as the weapons used.
4. **The search is a minigame.** Each clue is buried in the scene as a block that looks like the one it
   replaced. The detective brushes it out with a brush, then analyses the item at a scanner.
5. **Solving the case files wanted points** against each suspect, with a fine and jail time if the
   server has set them.
6. **Police arrest.** Handcuffs put the suspect on a leash. The officer walks them to a processing room
   (there are no teleports, and a compass guides the way) and sentences them in the jailing form. A
   player can also turn themselves in with `/hs surrender`.
7. **The sentence is served.** The clock runs only while the prisoner is online. It comes down by
   mining in the jail mine or by paying bail. Walking out of the jail makes the prisoner a fugitive
   until they are recaptured.

## What is in it

**Cases and evidence**
- Case board, claiming, per-detective progress, and release of cases a detective has left idle.
- Crime scenes, buried clues, the brushing minigame, and the evidence tools (magnifying glass, scanner).
- Fight replay: a case can be played back as the fight happened, at a speed you choose.
- Admin Search to find cases by player, and staff tools to change one case.

**Blame and fairness**
- Blame is worked out for each death from that victim's exchange, never from the whole fight.
- Self-defence, defending others, duels (`/duel`), and consent (`/consent`).
- Fights and duels show a bar while they last, and the bar flashes when they end.
- A kill limit that stops repeat killers, and hazard rules that charge a fall or lava to whoever sent
  the victim there.
- Guns from WeaponMechanics are recorded as shots, and a shot that missed is recorded too.

**Records, wanted points and fines**
- Police and criminal records, wanted points with history and stars, and the wanted board.
- Fines levied at jailing, debts that collect over time, and payouts for detectives and police through
  Treasury.
- Voiding: staff void a case or a charge instead of deleting it, and the owner reviews every void. The
  audit (`/hs admin audit`) finds wanted points that the current blame rule would no longer hold.

**Jail**
- Sentences, bail priced from the time left, the property room, the jail mine, escape and recapture.
- Officer tools: handcuffs, baton, taser and pepper spray.

**For operators**
- Discord webhooks per event, PlaceholderAPI placeholders for wanted level, and LuckPerms groups for
  prisoners and fugitives.
- Every menu is a Paper dialog, and every screen has a permission gate.

## Requirements

- Paper 26.3 and a Java 25 runtime.
- MariaDB or MySQL. There is no flat-file mode.
- WorldGuard and packetevents. The plugin does not start without them.

These are optional, and each one degrades on its own when it is missing:

| Plugin | Without it |
|---|---|
| Vault | Bail cannot be charged, so every payment is refused. |
| Treasury | Payouts and fine collection are off. |
| WeaponMechanics, MechanicsCore | A shooting is recorded as a melee hit and a miss is not recorded. |
| PlaceholderAPI | The wanted placeholders are not registered. |
| LuckPerms | Prisoners and fugitives get no permission groups. |
| Essentials | Offline players are not sent mail. |
| PlayerNotifications | Offline players get Essentials mail instead of an inbox. |
| Nexo | Tools use plain Minecraft items. |
| Directions | There are no guidance arrows. |
| Namebook | Java names come from the server's cache and then Mojang. |
| Floodgate | Bedrock names come from the Geyser Global API. |

## Installing

1. Put the jar in `plugins/`, with WorldGuard and packetevents and any optional plugins you want.
2. Start the server once. The plugin copies `config.yml`, `messages.yml` and the whole `game-config/`
   folder out of its jar. Every key has a comment above it that says what it does.
3. Fill in the `mysql` section of `config.yml`, then restart. The plugin creates and migrates its own
   tables.
4. Flag your regions in WorldGuard for the jail, the processing room, the jail mine and solitary
   confinement. The flag names are set in `game-config/police-regions-config.yml`, and the flags are
   registered at boot.
5. Give your staff their permissions. Everything defaults to op except a few player nodes (your own
   records and sentence, your own bail, and `/911`).

**Upgrading from before 2.0.0 needs an operator.** The first boot renames every table. Back up the
database and read the [2.0.0 upgrade notes](https://github.com/MCCitiesNetwork/homeland-security/blob/2.0.0/docs/RELEASE-NOTES-2.0.0.md) first. It also covers
the way back.

## Commands

The root is `/homelandsecurity`, or `/hs`. Plain `/hs` opens Home, which has a button for every screen
you may use. `/hs help` lists every command you are allowed to run, with a line on what it does.

Shortcuts for the common ones: `/911`, `/cases`, `/wanted`, `/debt`, `/duel` and `/consent`.

Commands are Paper Brigadier commands, so every argument tab-completes. The staff tree is under
`/hs admin`.

## Permissions

All nodes are declared in
[paper-plugin.yml](platform/paper-plugin/src/main/resources/paper-plugin.yml), each with a
description and its default. The roles that matter most:

- `homelandsecurity.detective` claims cases and brushes clues.
- `homelandsecurity.officer` lets the combat tools obey you.
- `homelandsecurity.police.jail` (or `admin.tools`) opens the jailing form.
- `homelandsecurity.admin.tools` opens the admin tree.
- `homelandsecurity.jail.exit.bypass` lets staff teleport past the jail escape blocks. Every use is
  logged to the console.

A screen that needs a node shows nothing to a player who lacks it, so a revoked permission takes
effect even while a menu is open.

## Configuration

Everything ships in the jar and is copied out on the first boot:

| Path | What it holds |
|---|---|
| `config.yml` | The database connection, logging and a few core switches. |
| `messages.yml` | Chat and command lines. |
| `game-config/*.yml` | One file per system: jailing, bail, fines, duels, the kill limit, wanted stars, crime scenes, the minigame, and so on. |
| `game-config/menu-config/` | One file per screen, and `dialog-style.yml` for the shared look. |
| `game-config/notification-config/` | Notification templates by audience, and the Discord webhooks. |
| `game-config/tool-configs/` | One file per tool. |
| `game-config/driven-clues/` | One file per kind of clue. |
| `defaults/` | A reference copy of every shipped file, rewritten on each load. |

The plugin never writes your files after it first copies them. A key that a new version adds, and your
copy lacks, is read from the shipped file, and the console names it once. Run
`diff defaults/x.yml x.yml` to see what a version added.

A value of the wrong type is replaced by the shipped value for that key alone, and the console says
which. A blank template switches that message off.

`/hs reload` reloads everything except WorldGuard flag registration. It is all or nothing: if one
file cannot be read, nothing changes and the console names the file and the reason. An unreadable
`config.yml`, `messages.yml` or `police-regions-config.yml` at boot stops the plugin from starting.

`/hs admin config <name>` shows what the plugin actually loaded for a file.

## Using the API

Other plugins compile against the `api` module, published as
`com.minecraftcitiesnetwork:homelandsecurity-api` on `https://maven.minecraftcitiesnetwork.com/releases`. The classes are inside the HomelandSecurity jar on the server, so
declare it `compileOnly`, never shade it, and name `HomelandSecurity` as a dependency in your plugin's
descriptor. Its types are under `com.minecraftcitiesnetwork.homelandsecurity.api`.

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
    compileOnly("com.minecraftcitiesnetwork:homelandsecurity-api:2.1.0")
}
```

The POM lists paper-api, WorldGuard, packetevents and `org.jetbrains:annotations` at `compile` scope,
because the api's signatures name their types. A Gradle build keeps them compile-only. A Maven build
should declare the api `provided`.

The api is a Bukkit service. HomelandSecurity registers it once it has finished starting, which is a
few ticks after the server starts ticking. So it is absent while the plugin starts, absent if the boot
failed, and gone once the plugin is disabled. Do not look it up once in your own `onEnable`. Look it
up where you use it:

```java
import com.minecraftcitiesnetwork.homelandsecurity.api.HomelandSecurityApi;

HomelandSecurityApi api = Bukkit.getServicesManager().load(HomelandSecurityApi.class);
if (api == null) {
    return; // not installed, still starting, or it failed to start
}
api.jailingManager().getActiveSentence(playerId);
```

You can also listen for Bukkit's `ServiceRegisterEvent`. The api hands out managers and plain values,
never a config object. The blame rules are deliberately not in it, since they are policy that servers
tune.

## Building

Use the Gradle wrapper. It provisions a Java 25 toolchain by itself, so a machine with JDK 21 works.

| Command | What it does |
|---|---|
| `./gradlew build` | Compiles, runs the tests and makes the shaded jar at `platform/paper-plugin/build/libs/HomelandSecurity-<version>.jar`. Needs Docker. |
| `./gradlew compileJava` | The quickest check while editing. |
| `./gradlew test` | The unit and database tests. |
| `./gradlew runServer` | Starts a Paper 26.3 server in `run/` with the dependencies downloaded. |
| `./gradlew plugwrightTest` | Live-server tests with bots, about forty minutes. Needs Docker and Node. |

The database tests run against a real MariaDB 10.11 in a container, so `build` fails without Docker.
`-PskipDatabaseTests` leaves them out. [TESTING.md](TESTING.md) says what is automated and what needs a
person.

The build is three modules, and dependencies run one way: `platform/paper-plugin` depends on `core`,
which depends on `api`.

| Module | What it is |
|---|---|
| `api` | The contract other plugins compile against. The only published module. |
| `core` | Persistence and the rules: the database, schema and migrations, and what decides blame, records and debts. |
| `platform/paper-plugin` | The plugin: commands, screens, listeners, every config file, and all the tests. |

Code is packaged by feature (`investigation`, `jail`, `record`, `fine` and so on), not by layer.
[CLAUDE.md](CLAUDE.md) holds the conventions and the reasons behind the rules, and it is the place to
start before changing code.

## Licence

MIT. See [LICENSE](LICENSE).
