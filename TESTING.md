# Testing HomelandSecurity

Three tiers. `./gradlew build` covers what a machine can check without a server. `./gradlew
plugwrightTest` runs bots against a real one. The rest needs a person, and this file says which is
which so none gets assumed.

## Automated

`./gradlew build` runs everything, and needs Docker for the database tests. About a minute and a half.

| What | Covers |
|---|---|
| Rule tests | Who a case blames, whether a killing was self-defence, how a victim died, whether a stored row survives the round trip |
| `wiring/` | Dialog buttons, every shipped config file against its type, schema drift, migrations, permissions, soft-dependency class loading |
| `config/yaml/` | Seeding a missing file, filling a new key in memory without touching the operator's file, blank settings surviving, refusing one bad value |
| `database/` | The migrations, the shipped DDL and the mappers against a real MariaDB 10.11, via Testcontainers |

The `database/` tests **need Docker and fail without it**. They used to skip, which let a green
build say nothing about the migrations. CI has Docker. The one way to leave them out is
`-PskipDatabaseTests`, which leaves out every `*IT` class and says so in the output. The Windows CI
leg uses it, since its Docker runs Windows containers. Nothing else skips them.

## Live server

```
./gradlew plugwrightTest
./gradlew plugwrightTest -PtestFiles=jail      # one spec
```

Starts a real Paper 26.3 server with the built jar, joins bots to it and runs the specs under
`platform/paper-plugin/src/test/e2e/tests/`. About forty minutes for all of it, twenty minutes of it
the `pvp-` specs; `-PtestFiles=jail` runs one spec. It is never part of `build`, `check` or `test`.
It needs Docker, for a throwaway `mariadb:10.11` that keeps its data in memory, and Node. The
database is the same image the `database/` tests run on through Testcontainers
(`MariaDBContainer("mariadb:10.11")`), and the MariaDB version production runs, so the plugin meets one engine in all three. The container is removed when
the build ends, however it ends. `-Pe2eLane=1` moves the server, its console and its database to ports
of their own and names the database apart, so a second checkout can run the specs beside this one.

**CI runs these only when started by hand, never on a pull request or a schedule.** They need Docker
and Node, download a Paper jar and six plugin jars, and take minutes, so
`.github/workflows/live-tests.yml` runs `plugwrightTest` on the branch it is started on from the
Actions tab. A failed run keeps the server's log as an artifact. Run them before a change near
commands or dialogs is merged: nothing else shows a command that changed on a branch.

A spec whose lines are listed in `e2eExpectedLogLines` must cause them: when it ran and the log holds
no line an entry matches, the run fails, since that entry would then excuse a real error.

A run fails for two more reasons beyond a spec. After the specs, the server's `logs/latest.log` is
read, and the run fails if the plugin never logged that it enabled, never logged that it registered
`HomelandSecurityApi` (the last step of its boot chain), or the log holds an `ERROR` line, the first
line of an exception, or a stack frame of the plugin's own code under a line of any level. A spec
sees chat and dialogs and never the console, so a handler that throws can leave every spec green. The
one list of lines a spec may cause on purpose is `e2eExpectedLogLines` in
`platform/paper-plugin/build.gradle.kts`, each the whole line as a regular expression, with the spec
that causes it and how many times: `self.spec.ts` breaks `duel-config.yml` once on purpose. The same
line logged more often than that fails the run. An exception printed under an expected line is
expected with it, but a frame of the plugin's own code under it is expected only where the entry
says so (`ourStack`), as the two `duel-config.yml` lines do. A plugin whose database is down registers
every command and still answers tab completion, and this is what catches it.

| Spec | Holds |
|---|---|
| `boot.spec.ts` | A player can join and `/hs help` answers with its first line, whole |
| `command-tree.spec.ts` | Every word the server offers by tab completion under every root command, for staff and for a player with no extra permissions, against `snapshots/command-tree-*.json` |
| `command-outcomes.spec.ts` | What each of 58 commands does - the screen it opens, or the first message it says, whole - for both, against `snapshots/command-outcomes-*.json`. A command the server could not parse is shown typed out in full with `<--[HERE]` where the server stopped reading |
| `command-help.spec.ts` | Every line of `/hs help`, for both, against `snapshots/command-help-*.json` |
| `home-navigation.spec.ts` | Home opens My Status, Back returns, and a plain player is offered exactly the four player buttons |
| `screens.spec.ts` | Every screen a crawl from Home reaches, for staff and for a player: its title, body, buttons, their roles and its inputs, against `snapshots/screens-*.json`. Held exactly only when run alone; after other specs, a screen that reads differently fails it, and so do a title in the snapshot that no screen reached has and a walk that reaches under 80% of the snapshot's screens. The staff snapshot holds 33 screens, so that floor lets seven go before it trips: the missing title is what catches one that is gone. A list or Home that other specs' rows give more buttons is the same title under another key, and passes. A screen deeper than the crawl walks is a failure that names it |
| `fights.spec.ts` | Who a case names: the killer, a fair share, a bystander, the world as a dealer, a fall somebody was sent on, self-defence and stepping in |
| `lawful.spec.ts` | What opens no case: a duel and its grace, consent, a region that makes none, a suicide, a creature |
| `cases.spec.ts` | A murder from the report to the verdict through the case board: claim, suspects, steps, solve, the wanted point |
| `scene.spec.ts` | The same worked in the world: the body, the search, the clues, the scanner |
| `roles.spec.ts` | What each permission lets a player open, and that a lost one closes the dialog |
| `records.spec.ts` | Wanted points filed by hand, voided, reviewed, upheld and reinstated |
| `jail.spec.ts` | Jailing, the sentence running down, bail, surrender, the processing room, release |
| `fugitive.spec.ts` | Prisoners who walk out: the grace, the escape, the wanted point, recapture, solitary |
| `staff.spec.ts` | What staff do to a case from its admin screen, and the life of a voided one |
| `self.spec.ts` | A player's own settings, `/hs reload`, a replay, an emergency report |
| `edges.spec.ts` | Typed input a modified client could send, stale screens, two players acting at once |
| `tracking.spec.ts`, `tracking-rules.spec.ts` | Following a player: who is offered Track, the compass on the action bar, what breaks it, what ends it |
| `tools.spec.ts`, `tools-rules.spec.ts` | Handcuffs, the baton, the taser and pepper spray in use, the escort to a processing room, and the total kill limit |
| `brushing.spec.ts`, `brushing-rules.spec.ts` | The clue search played with a brush: finding the clues, brushing them out, running out of time, and who may brush |
| `pvp-melee.spec.ts`, `pvp-melee-rules.spec.ts` | Real swings: the cooldown, armour, critical hits, sweeps, Fire Aspect, shields, totems, Thorns, the evidence each weapon leaves; a burn a defender lit finishing his attacker after he died, judged in the life he lit it in |
| `pvp-ranged.spec.ts`, `pvp-ranged-rules.spec.ts` | Bows, crossbows, tridents, snowballs, rockets, splash and lingering potions; hits, near misses and what a miss starts |
| `pvp-hazards.spec.ts`, `pvp-hazards-rules.spec.ts` | Deaths with no attacker on them: a fall somebody was knocked into, lava, cactus, TNT, crystals, lightning, pets, creatures |
| `pvp-brawls.spec.ts`, `pvp-brawls-rules.spec.ts` | Fights of three and four, two fights side by side, stepping in, duels interrupted, consent, the kill limit, who is in combat |

Every spec has to pass after any other: the server and its database are shared by the whole run,
and the order the specs run in is the order the file system lists them. A spec finds its own case
or record by name and never by its place in a list, and `screens` holds its snapshot exactly only
when it had the server to itself (`-PtestFiles=screens`).

**A snapshot is what the plugin did when somebody last looked and agreed.** A snapshot that is not
there fails the run, naming the path it looked at. When a command or a screen is added or changed on
purpose, or a snapshot is new, run `UPDATE_SNAPSHOTS=1 TEST_TIMEOUT=900000 ./gradlew plugwrightTest`
and read the diff of the JSON before committing it. `UPDATE_SNAPSHOTS` is refused when `CI` is set, and
a tree is walked twice before it is written (hence the longer `TEST_TIMEOUT`), so a tab completion the
server dropped is not written down as "nothing". A list of more than 30 values, such as every config's
name, has only its first value walked, and the snapshot says so under a key of its own.

What a bot can do, in `platform/paper-plugin/src/test/e2e/lib/`:

- **Read a dialog** (`dialogs.ts`): its title, its body lines, every button's label, tooltip, colour
  and whether it is bold or obfuscated, the exit button, and each input with its type, starting
  value and options. `openWith(player, '/hs')` runs a command and returns the dialog.
- **Press a button** (`pressAndFollow(bot, dialog, 'My Status')`), typed inputs included, and read
  the dialog that follows. `press` can also send what no real box allows, which is how `edges`
  checks that the server does not trust the client.
- **Crawl** (`crawl.ts`): open every screen reachable from one, without pressing anything that acts.
- **Be the same player across a story** (`createPlayer({ as: 'crook' })`). Inside one
  `describe.serial` block, every test that asks for a player `as` the same name gets the same bot,
  still joined, so a later part of the story can read what an earlier part did to it. A
  `createPlayer()` with no `as` is a new bot each time.
- **Ask for tab completions** (`commands.ts`) and **say what a command did** (`outcomes.ts`).
- **Act in the world** (`world.ts`, `cases.ts`, `jail.ts`): walk, hit and be hit, die, right-click a
  body or a scanner, and wait for a chat line or a database row (`chatLine`, `dbUntil`).
  `reportedMurder` sets up a killing and returns the case. `grant` and `revoke` change a bot's
  permissions through LuckPerms. `uuidOf(bot)` is the account a query is scoped to: a query over a
  whole table passes on whatever another spec left there.
- **Check for leaks** (`leaksIn`, `leaksInDialog`): a raw UUID, an unbound placeholder or a message
  key shown as text.

The `pvp-` specs fight for real: an item in hand, `bot.attack`, a drawn bow, a thrown potion
(`combat.ts` and the `combat-*.ts` beside it). `mineflayer-pvp` has two bots chase and fight each
other. A bot only takes knockback through `feelsKnockback` in `combat-hazards.ts`: Mineflayer
misreads the velocity a 1.21.9+ server sends. What a case stores is read in one place each: its
hits in `attacks.ts` (`storedAttacks`), its clues and its self-defence flag in `case-rows.ts`.
`npm run build` type-checks the whole harness, and fails on a local or a parameter nothing reads.

A hit is `/damage <victim> <n> minecraft:player_attack by <attacker>` unless the spec is about the
swing itself. It is the same damage event with the attacker on it, but it skips the attack
cooldown, critical hits, sweeping, enchantments and the extra knockback of a sprint. A spec that
needs those has the bot swing (`bot.attack`) or shoot.

What nothing here reaches: guns, since WeaponMechanics is not on the test server; fines and debts,
since Treasury is not; how a dialog looks; Bedrock clients.

### How the bots join a 26.3 server

The bots run on MCCitiesNetwork's forks: plugwright (`com.minecraftcitiesnetwork.plugwright` from
the MCN Maven repository, and its runner from the git tag `runner-v<version>`), and Mineflayer with
the forks of minecraft-data, minecraft-protocol and prismarine-chunk under it, which speak 26.3. Upstream
Mineflayer stops at 26.1. The bots speak the server's own version, so no protocol translator stands
between them. What else it takes:

- **One copy of each fork.** `package.json` names the same Mineflayer commit the runner depends on,
  so npm keeps one Mineflayer, and one minecraft-data under it, the fork's. `npm ls mineflayer
  minecraft-data` shows which copies are installed.
- **Paper build 222.** Plugwright takes the newest build Paper lists for a version, which need not
  be the one the plugin compiles against. The `e2eServerJar` task puts the build the plugin compiles
  against where plugwright looks, checked against its SHA-256.
- **Every movement packet is followed by `tick_end`.** A real client ends each tick with one, and
  since 26.3 the server kicks a client that does not ("Invalid move player packet received"). The
  Mineflayer fork sends it after each tick's movement, so nothing in the specs sends one.
- **Each bot has a name of its own** (`pw_<run>_<n>`). The database outlives a test, and a name
  used twice finds the last test's record.
- **A bot waits a tick before it presses a button.** Paper makes a dialog's buttons clickable on the
  tick after it sends the dialog. A bot answers in the same tick, which no person can, and a press
  that early is dropped without a word.

- **A packet the tests write by hand is looked up, never numbered.** Mineflayer does not know the
  layout of a button press, so `dialogs.ts` writes it, under the id the bot's own data gives for
  the name. Written as a fixed `0x41` it was right on 1.21.11 and another packet on 26.1, where the
  server dropped it and no next screen came. A click on an entity changed shape in 26.1 as well;
  `cases.ts` writes whichever the bot's version has.

More, for whoever writes the next spec:

- **The server answers one tab completion a tick** and drops any other in the same tick, silently.
  It also says nothing at all when there is nothing to suggest. `completionsFor` paces its requests
  and numbers them, and the tree spec walks a differing part a second time before it calls it a
  difference.
- **A bot may send one chat line or command a second** and no more: the server counts each as 20
  against a limit of 200 and gives back 1 a tick, and kicks a bot for spamming. `outcomeOf` keeps
  that gap, so a command that answers at once still costs a second.
- **A test may run for 30 seconds** unless `TEST_TIMEOUT` (milliseconds) says otherwise. A long walk
  is still split into parts inside a `describe.serial` block, so a failure names the part that failed
  and the default limit holds. `-PtestNames` skips such a block whole or runs it whole.
- **Two hits need 600 ms between them.** A player hurt is invulnerable for half a second, and a hit
  inside that is dropped.
- **26.3 renamed the game rules** (`spawn_mobs`, `natural_health_regeneration`,
  `immediate_respawn`). An old name fails without stopping anything.
- **WorldGuard regions are written to its file before the server starts** (`writeFiles` in
  `build.gradle.kts`). The console cannot set a flag that holds a location.
- **Each test stands somewhere of its own** (`gather`, `freshSpot`). A fight holds everyone near
  it, so two tests on one spot read each other's hits. The floor has about 700 spots, none near the spawn where idle bots stand (`FLOOR` in `world.ts`), more
  than a whole run takes: with 256 a run of 450 tests came round to used ground, and found bodies
  and fights it had not made. A helper that wants room around a spot asks `hasRoom`. The ranged specs
  lay out their own lines of fire on the southmost quarter, which `freshSpot` leaves alone.
- **A body is found by being nearest the spot.** A neighbour's victim can die a block or two from
  where they were stood, and clicking their body reports their case.
- **The floor has edges.** A bot that walks off it falls out of the test. Keep walks short.
- **Nothing the world grew stands above the floors.** The world is generated afresh with a random
  seed whenever its folder is deleted, so its ground lies anywhere. The floors are stone at y = 99,
  and `test-world.ts` makes everything above them air up to the top of the world, with four blocks
  round each, at the start of every run. Only air from y = 100 to 104 was cleared before. Under a
  mountain that left a room five blocks high: the spawn moved up to the mountain's top, a bot put six
  blocks up for a mace smash stood in stone and choked (an unattributed hit in the case), a block set
  25 blocks up never fell, and what a failed test built above the fifth block was still there in the
  next run. Below the floors the world is as it grew, so what lies past an edge still varies.
- **A bot sees another's teleport a tick or more late.** The bot teleported knows at once; the
  others are told when the server next sends where it is. `entityOf` in `combat.ts` waits until the
  bot sees the other where they are. A test that aimed sooner aimed at the spawn, where the other had
  joined and every test's own `player` bot stands: a thrown trident passed the victim by two blocks
  and hit that bot sixteen blocks on. Aim through `entityOf`, never `bot.players[name].entity`.

`node_modules/`, `dist/` and `generated/` under `platform/paper-plugin/src/test/e2e/` are not committed. The first run
downloads Paper and the four plugins the server needs. `acceptEula.set(true)` in the `plugwright {}`
block of `platform/paper-plugin/build.gradle.kts` records agreement to the Minecraft EULA for that server, so running the
tests is agreeing to it.

`generated/` is kept between runs, worlds and downloaded jars included, and grows (the world is tens
of megabytes). `./gradlew cleanE2e` deletes it, and the next run downloads again. `ops.json` is deleted
at the start of every run, so the bots' operator status does not pile up. Every version the server
needs is in `gradle/libs.versions.toml`; `e2eServerJar` fails with what to change when `minecraft` or
`paper-api` moves from the build the tests are pinned to.

## Manual

Some things no test will ever reach: packet-level brushable animation, NPC visibility, how a
dialog looks, anything a player has to walk to, Bedrock clients, and the combinations of ten
optional plugins.

### Setting up

```
./gradlew runServer
```

This downloads WorldEdit, WorldGuard, packetevents and WeaponMechanics and accepts the EULA first.
The plugin seeds its config files out of its jar on the first boot and never writes to them again,
exactly as on a real server. `./gradlew stageGameConfig` throws
away edits made in `run/` and copies the repo's files over them.

You still need to supply by hand:

- **A MySQL** reachable from `run/plugins/HomelandSecurity/config.yml`. `mysql.enabled: false` is not
  an escape hatch — the plugin disables itself.
- Whichever **optional** plugins the profile you are testing calls for.

### Profiles

The untested surface is which optional plugins are present, so vary that deliberately rather than
always testing the one arrangement you happen to have installed.

| Profile | Plugins | Proves |
|---|---|---|
| Minimal | WorldGuard + packetevents only | Every soft-dependency gate degrades instead of breaking |
| Full | All ten optional | The ordinary configuration |
| No economy | No Vault, no Treasury | Payouts and bail refuse cleanly rather than erroring; fines are still recorded as owed |
| No PlaceholderAPI | Everything but PAPI | The class-loading guard around `registerPlaceholders()` |
| Guns | WeaponMechanics + MechanicsCore | Shots record as shots, misses open fights, and a shootout does not cost a tick |

`IntegrationResolverTest` covers which backing gets chosen for each of these. What it cannot cover is
whether the chosen one then works, which is what these profiles are for.

### Checklist

Ordered by consequence. Run 1–4 after any change near boot; the rest before a release.

1. **Boot.** Plugin reaches enabled. No `... is not initialized yet` in the log. All tables present,
   and `homelandsecurity_schema_version` holding the newest migration.
2. **Degraded boot.** Stop MySQL partway through startup. The fallback path should run, and — the
   important part — **a death must still produce exactly one investigation, not two.** There is a
   guard against double-registering `DeathInvestigationListener` and nothing automated reaches it.
   Two investigations per death is the failure it exists to prevent.
3. **Config upgrade.** Delete a key from a file under `run/plugins/HomelandSecurity/game-config/`
   and restart: it comes back with its comment, the rest of the file unchanged, and the console
   names it. Blank a template and restart: it stays blank. Break a value (a word where a number
   goes): the console names the key and the shipped value it fell back to.
4. **Reload.** `/hs reload`, then confirm a config change actually takes effect. Several classes now
   receive a supplier rather than a config value precisely so a reload still reaches them; getting
   that wrong is silent, and this is the only thing that catches it.
5. **Dialogs.** There are 73; `DialogWiringTest` finds each one and proves its buttons are wired, its
   layout is the shared one and it is on the trail. Only a person can see the rest. On every screen:
   - **Layout.** The title reads `AREA » Subject` and names the case or player. The buttons are one
     column of one width. Back, Cancel or Close sits alone at the bottom, and Escape does what it
     does.
   - **Back.** Back names the screen it returns to and lands there, on the same page and filter.
     A screen opened by command shows Close. A debt opened from a player's file, then Open File,
     goes back to that file rather than opening a second.
   - **Results.** An action lands on the next screen with a green status line, or a red one naming
     what went wrong. Nothing answers in chat except the crime scene, a replay, an escort and a duel,
     which close the dialog. Stop the database and press Mark Upheld on a void: the screen comes back
     with the red action-failed line, and the console logs the failure once. Solve, drop or delete a case opened with `/hs investigation open
     <case>`: you land on a fresh case board, not on a closed dialog. A delete shows Loading first, and
     still lands on the board, never on Case Admin of the deleted case.
   - **Stale screens.** Leave a confirmation open and change what it acts on from another account:
     delete the case behind Remove Detective, or reinstate the void behind Delete. Then confirm: the
     screen under it shows a red line saying why. The same for a button on a screen: void a case
     while its steps screen is open, then press Track; release a prisoner while their bail screen is
     open, then press Pay; void a wanted point while it is open, then press Delete. Each comes back
     with a red line, never a closed dialog. Take the permission away instead, then click any
     button but Back: the dialog closes and nothing runs, with no line in red or in chat. Try it on a
     confirmation, on Admin Tools and on a list: take the permission away while Outstanding Debts is
     open, then click a row, Next or Show. Take `homelandsecurity.wanted.create` while the charge form
     is open, `homelandsecurity.duel` while a challenge is open, or `homelandsecurity.jail.surrender`
     while Surrender is open, then confirm. Do the same to a button that opens a screen of its own
     node: take `homelandsecurity.void` while a wanted point is open, then press Void; take
     `homelandsecurity.audit` while a jailing is open, then press Audit. The dialog closes, as for
     any other button. Take `homelandsecurity.police.jail` from an officer while the jail list or the
     jailing form is open, then pick a jail or Send: the dialog closes and nobody is jailed. An
     officer without `police.jail` who right-clicks a suspect in custody gets no jail list; one with
     `admin.tools` instead does. Give a player `homelandsecurity.debt.others` without
     `homelandsecurity.debt` and run `/debt`: chat says they can only see others' fines.
     Leave a case board section or a find's results open, delete one of its cases from another
     account, then click its row: the list comes back without the row, under a red line. Do the same
     on the admin search results, the audit list and a record's case list: the screen comes back
     under `case-gone-status`. Open an unclaimed case from the admin search results: it offers a
     detective the claim screen, as the board does; another detective's closed case, without
     `investigation.closed.all`, opens what the record says about it (the summary), not the case
     screen. A row on a player file's case list opens the same way: as the board would, or the
     summary where the board would show nothing. Open a list three screens deep, such as a void's
     detail from the Voided list, take the list's permission (`homelandsecurity.void.review`), then
     press Back: the dialog closes rather than drawing the list again. Take
     `homelandsecurity.record.criminal.other` while a player's file is open, then press Jail History:
     the dialog closes. Do the same with the file's wanted points or a jailing open, then click a row
     or Next: the dialog closes. On Debt Detail without `record.criminal.other`, the Jailing button is
     not there, as Open File is not. Take `homelandsecurity.jail.bail` while another player's bail
     screen is open, then press Pay: the dialog closes and nothing is paid. Pay off a debt from
     another account while Outstanding Debts is open, then forgive all of a debtor's fines from their
     file and press Back: the list no longer has those debts, and its count and total owed have gone
     down. A debtor whose name cannot be found shows as unknown, and pressing Back to the list again
     shows no Loading screen for them. A debt owed to a government that first appears while the list
     is open names that government after Back.
   - **File or record.** With `record.criminal.other`, `/hs record criminal <other>`, a Most Wanted
     row for somebody else and `/hs wanted create <other>` (after filing) all open that player's file;
     your own Most Wanted row and `/hs record criminal` open your own record.
   - **Charge form fines.** Switch fines off in `fines-config.yml` and `/hs reload`, then file a
     charge with a fine: it lands under an amber line with a `!`, saying the fine is levied only if
     fines are switched on before the jailing. File one with no fine, or with fines on: the green
     filed line. No test reaches which line the form picks.
   - **The case board's permission.** Give a player `homelandsecurity.detective` without
     `homelandsecurity.investigation.list`: Home shows Case Board, and `/cases`, `/hs emergency menu`
     and `/hs investigation` all open the board. Give another only `investigation.list`: the same four
     ways open it. Click a New-case notification's link: the case opens as its board row would. On
     the `investigation.list`-only account, click an Unclaimed row on the board: the case opens
     read-only, with no claim screen; `/hs investigation open <case>` does the same. Give an account
     `admin.tools` but neither `detective` nor `investigation.list`, open a case from Admin Search,
     and delete it from Case Admin: you land on the search results with the deletion's result line,
     never on Case Admin or the case screen of the deleted case. Delete one reached from a player
     file's case list: you land on that list. On a detective account, solve or drop a case opened from a
     player file's case list or Admin Search: you land back on that list with the result line, not on a
     fresh board. On the `admin.tools` account, open an unclaimed case from Admin Search: it opens
     read-only; an account with neither the board's nodes nor a staff screen reaches no unclaimed case.
     On a record summary
     (a record's Case History, or a staff row the board would not open), Open Investigation shows
     only when your case board would open that case.
   - **Claims.** Open the claim confirmation for one emergency call on two detective accounts. Claim
     on one: the confirmation goes and the case opens with a green line, and Back returns to the
     calls. Then claim on the other: the confirmation goes, and the calls come back with a red line
     saying the case is taken and the call no longer listed. Nothing goes to chat. Then, on a third
     detective account, sneak-right-click that case's body, or run `/hs investigation open <case>`, and
     let somebody else claim it before you confirm: the confirmation stays with the red line and no
     Claim button, and Cancel closes it. Never a closed dialog with no reason. Open the same
     confirmation for a case already taken, and on an account without `homelandsecurity.detective` or at
     its case limit: it opens with no Claim, under the line a click would have given.
   - **An action's Loading has no exit.** File a charge whose victim is a name the server has never
     seen, so Loading shows while it is looked up. The Loading screen has no Back, and Escape does
     nothing. Its one button hides the window; the result still opens a few seconds later with its
     green line, and the charge is filed once. Open Surrender in a processing room, then walk out of
     the room before you confirm, or have your wanted points cleared: Surrender comes back with the red
     line and no Surrender button, and "Not yet" closes it.
   - **Loading.** A screen that reads the database first shows Loading, then the screen. Leave the
     Loading screen with Back and the screen does not pop up later. Back to the steps screen or the
     wanted board shows Loading in its place while it reads again, and Back from that Loading screen
     goes where Back from the screen would. A load that fails shows a red line
     on the screen you came from, not in chat. A page turn that loads keeps the old page under the
     Loading screen. Find a player by name on Outstanding Debts, Voided and the Closed cases: the
     first find may show Loading for a moment, and the server does not stall on a long list.
   - **Not ready.** Straight after a restart, before the cases, debts and voids have loaded, open the
     case board, My Debts, Outstanding Debts, Emergency Calls and Voided, from Home and by command.
     Each answers with the red not-ready line on the screen you asked from, or alone with Close when
     nothing is under it. Nothing goes to chat.
   - **Lists.** A long list shows Previous and Next, and the page line only when there is more than
     one page. On a list with a find box or options, Show applies them from page 1, a page typed in
     the box goes there, and a page that is not in the list comes back with a red line. On the
     Closed cases, type a player's name and page 2 together: it lands on page 2 of that player's
     cases, not on a red line.
   - **Typed names.** Look Up a Player, the case board's find, the case search, Case Admin's Add
     Detective and File Charges each take a name. Type the name of an account that has never joined:
     Loading shows while it is looked up, then the screen. Type a name nobody owns: the form comes
     back with what was typed and a red line. `/hs search suspect <nobody>` shows that line on
     a screen of its own, with Close. With the server cut off from Mojang, a name it has never seen
     comes back as the load-failed line, not as nobody, and is asked again the next time; by command,
     chat says the lookup failed rather than that nobody has the name. On the Closed cases, a find that
     cannot reach a name shows within 5 seconds, and a second find asks for that name again.
   - **Forms.** Leave a field blank and type a bad duration (`5x`) or fine (`12.50`): the form comes
     back with what was typed and a red line naming the field. File wanted points with the database
     stopped: the form comes back with a red line, and no green "filed" line comes first.
   - **Locked buttons.** A locked button explains itself instead of failing into a chat box the
     dialog is covering.

   Then each group. **Home** (`/hs`): a plain player sees My Status, My Debts, Duel and Settings, and
   each other button appears with its permission; the counts match the screens they open. Make a
   911 call, then open Home again: the Emergency Calls count has gone up. **My
   Status** (`/hs me`): kill counts match `kill-limit-config.yml`, Consent switches, Challenge to a
   Duel opens the form, Turn Yourself In shows only in a processing room. **Debts**: `/debt` lists
   each fine and Pay All states what the balance covers; a balance that covers nothing shows the
   list again with a red line; `/hs debts` searches by player, filters by
   government and sorts. **Player file** (`/hs player <name>`): cases filter by role, and each staff
   action shows only with its permission and confirms first. Track on the player file and Track on
   the wanted history open the same confirmation, and once you track, both offer Stop tracking. **Cases**: the board's find box opens a
   case reference and lists a name's cases; type the name of a player who has joined, such as
   "Cafe", whose name also starts one or two case references: it lists the player's cases.
   A reference that starts two cases and is nobody's name says it matches more than one case; Closed opens on the last 30 days; Case Admin changes the
   status, adds and removes a detective, lists and hands out item clues, sets a detective's progress
   and previews a delete. Move a solved case to cold in Case Admin, then Back to the board: the
   Closed list's Cold filter now shows it. `/hs investigation <case>` and `/hs investigation open
   <case>` open a case as its row on your board would: another detective's case read-only with
   `investigation.active.all`, to change with `investigation.override`, and refused in chat without
   either; tab completion offers only the cases your board shows. **Wanted** (`/wanted`): open somebody's file from the
   board, clear their wanted points, then Back to the list and to the board: neither shows them. **Emergency calls** (`/hs calls`): a
   row opens the claim screen, and a claimed call leaves the list. **Duels** (`/hs duel`): the
   challenged player gets a chat message with View, Accept and Decline; View opens a screen with
   Accept, and Decline in the exit slot; the challenge expires. Leave the View screen open while the
   challenger logs off, then press Accept: the screen stays with a red line, no Accept, and Close in
   place of Decline. **Fight and duel bars**: hit a player in a fight: both see the fight bar naming
   the other and counting down; when it ends, FIGHT OVER flashes. Duel: DUEL bar, then DUEL OVER.
   Hit a player who has consent on: you are told you started a fight, they are told they may defend
   themselves, and both see the fight bar.
   **Replay** (`/hs replay`): pause, direction, camera, watch from a player, stop and speed all work
   from the screen. **Settings** (`/hs settings`): Save stores each checkbox and the status line names
   what changed; consent changed during a fight is refused, in red, first. **Voided** (`/hs voided`):
   it opens on the voids to review, oldest first. **Admin Tools** (Home, with `admin.tools`): Reload reports its result in green; Scanners lists, adds the block you look at and
   removes with a confirmation; Minigames and Missed Shots show the same as their commands. A wanted
   charge shows Delete Charge to an admin, with the same preview `/hs admin wanted delete` prints.
6. **Full loop.** Crime, crime scene, clue minigame, investigation, suspect, solve, wanted level,
   jail, bail or surrender, release. Jail a player while they have an anvil, a grindstone and an
   enchanting table screen open, each holding something of theirs: nothing lands on the floor, and
   everything comes back at release. The unit tests stub what the server does with a work station
   as its screen closes, so only this shows it. Release a prisoner while they have a crafting table
   open with a stamped jail-mine item in the grid: the stamped item stays in the prison, and closing
   the screen afterwards drops nothing. Cuff a wanted player and have them disconnect: the officer
   gets the jail list, and sending the form lands on it under `sentenced-in-absentia-result`. Their
   next login takes them to the jail, searches them and starts the clock. Do it again, but have
   them log back in before the form is sent: they are taken to the jail at once and the dialog closes.
7. **Packets and corpses.** Brushable block animation and restore. A player corpse is a mannequin:
   it lies down in the victim's skin with their name and no "NPC" label, it survives walking far
   enough away to unload its chunk and coming back, and it is visible after a relog. Clicking it
   reports, claims or searches. After a restart there is exactly one body, not two.
8. **Scheduled work.** Sentence countdown, fugitive countdown, kill-limit decay, compass guidance —
   each over real elapsed time, not by reading the code.
9. **Bedrock.** One Floodgate client through a dialog-heavy flow.
10. **Guns.** With WeaponMechanics: shoot somebody dead, open the case. The attack screen shows
   the weapon's title, the distance and a compass direction; the suspect screen names the gun,
   not `iron hoe`; the scene lays a casing, not an arrow; the replay draws a tracer. Fire past
   somebody and miss: a fight opens against them, and firing into a wall beside a friend opens
   nothing. Repeat with `Use_Vanilla_Damaging: true` in WeaponMechanics' config. Remove
   WeaponMechanics and open a case recorded with it: still a shooting. Then the shootout: as
   many players as can be mustered on full auto in one arena with `/spark tps` open, and
   `/hs admin shots` afterwards - the tick task's share must not move with the shot rate, and
   the queue-full counter should read zero.
11. **Deaths that open no case, and defending others.** Three players. A hits B: C, standing
   nearby, is told they may step in; a fourth player out past the radius is not. C kills A, the
   case opens, and solving it gives C no wanted point and C's kill-limit count does not move. C sees
   a green `DEFEND B from A` bar counting down until stepping in; their first blow tells them they
   stepped in, and tells A that fighting back is not self-defence. Again, with A killing B first: C's
   bar reads `B died` and counts down ten seconds; strike A inside it and C gets no point, outside it
   `TOO LATE TO DEFEND B` flashes and a kill is charged. Have A kill C after C stepped in: A is charged. Deny
   `police-murder-cases` on a region and kill somebody inside it: no case, no kill counted, and
   nobody is told they may defend anyone. `/duel` a player, accept from the chat buttons, and kill
   them: no case, and the duel ends. Start another, let it run to its warning and then its end, and
   kill after that: a case opens. A third player killing a duellist mid-duel opens a case. Start another and have a
   third player hit one of the two: all three see the line flash above the hotbar, the duel is over,
   and the third player's hit is a crime. One hit between the two inside two seconds is still no
   crime; the next one is. Do it again with a duellist hitting the third player first.
12. **Discord.** Put a real webhook URL under `webhooks` in `discord-webhooks-config.yml` with
   `[player-jailed, case-solved]`, `/hs reload`, jail somebody: one embed arrives, the name in
   bold and nothing pinged even if the reason says `@everyone`. Add a second webhook with the
   same URL and the same event: the console warns and the post arrives twice. Delete the webhook
   in Discord and jail again: the console names the fix and the server does not stall. Jail ten
   people in a row: every post arrives, some a second or two late, none dropped. Then list every
   event on one webhook and run the full loop (item 6) plus an escape, a recapture, a duel and
   `/hs admin investigation <case> detective add <name>` for an offline player: each step posts
   once, `case-suspects-named` is the only post that names the killer, and nothing in the console
   says "Asynchronous event" - the payout and the admin assignment both complete off the main
   thread and hop back before announcing.
13. **Fines.** Needs Treasury, and a jail region wearing the government-account flag. File a charge
   with a fine through `/wanted`, give the player less money than the fine, and jail them: their
   balance empties, the government's rises by the same, its Treasury ledger names the reason, and
   the player is told what is still owed. `/debt` lists it by government name, never a number or a
   UUID. `/eco give` them money: within `collection-interval-seconds` the rest is taken and they are
   told. Repeat with the player offline for the jailing: the notice arrives by mail. Jail at a jail
   with no flag and no `default-fine-government`: nothing is levied and the console names the jail.
   Kill the server with `kill -9` straight after a collection starts, restart, and let it collect
   again: the ledger shows the money taken once. That is also the place to write down what Treasury
   does with a repeated key - a silent no-op or an exception - since `FineDebts` leaves a debt
   alone rather than guess. Finally erase the case (`/hs admin investigation delete <case>`): the
   preview names the fine, and afterwards the paid part comes back out of the same government.
   Open Outstanding Debts with Treasury not installed: its governments show as unnamed, and Back to
   the list shows no Loading. With Treasury running but its database cut off, the console warns once
   per government that its name could not be read; restore it and press Back to the list: they are
   named, not kept unnamed.

14. **Hazards.** Three players, somewhere high with lava nearby. Fish a player off a ledge so the
   landing kills them: a case opens naming the fisher, its cause of death reads "Knocked into a
   hazard", the attack log opens the landing and names the fall and the fishing rod, and the
   fisher's kill-limit count goes up. In the fisher's pause menu, Statistics shows one more
   player kill. Note what the chat death message says - it is Minecraft's own. Repeat with a wind
   charge at their feet, and with a snowball into lava; let one burn to death a few seconds after
   climbing out. Then the ones that must name nobody: punch somebody, wait three seconds, have them
   walk into lava; fish somebody along flat ground and have them walk off a cliff ten seconds
   later; punch somebody who then launches themselves with their own wind charge; punch somebody
   standing beside lava away from it, and have them run back past where they stood into it at
   once; swing at somebody holding up a shield, and have them step into lava a moment later. Knock somebody into lava and let them burn to death ten seconds after climbing out: the
   case names whoever knocked them in. A launches B and
   C taps B in the air: the case names A. A rod-pulls B, B hits back in the air and dies of the
   fall: the case opens and A is not cleared as self-defence. `/duel`, then launch the other
   duellist to their death: no case, and the duel ends. Play a hazard case back: the launcher is
   not shown at the landing. Once with a throttled connection, to see that somebody whose client
   reports late is still followed. Set `hazard-kill-window-seconds: 0`, `/hs reload`, and fish
   somebody to their death: nobody is named, as before.
15. **Shared kills.** Two players beat a third to death, each doing about half: the case names
   both and both kill-limit counts go up by one. Have one of them only tap the victim: that one's
   count does not move. Have the victim start on one of the two first: that one's count does not
   move and the other's does. Punch somebody, wait ten seconds, and have them walk off a cliff:
   nobody's count moves. Kill somebody with TNT: the count of whoever lit it goes up, as it did.
   Reach the limit against a player, then try a fishing rod and a wind charge on them: neither
   moves them, and the blocked message shows.
16. **Voiding.** Kill a player to open a case and jail the killer. As a player with only
   `homelandsecurity.void`, open the case screen: Void Case shows, and its confirmation lists one
   charge, one jailing and one release. A blank reason reopens the dialog. A real reason releases
   the killer, removes the scene and the corpse, and the case is gone from `/hs search`. File a
   charge with `/wanted create` and open it from `/hs record criminal <player>`, Wanted
   Points: Void Charge shows and the points leave the level. Jail a player for two charges and
   void one: the jailing stays with fewer minutes, or they are released. A charge settled by
   `/hs admin wanted clear` shows no button. Then, with `homelandsecurity.void.review`, `/hs voided`
   lists both voids. Open the voided case: no close, drop or void button, and its replay runs. A
   detective whose case screen was open when the case was voided finds Drop and Close change nothing.
   Drop confirmation: as a detective, press Drop on a case with two detectives. The screen says every
   detective on it loses the case, and how many. Cancel keeps the case. Open it again, have an admin
   remove you from the case, then confirm: a red line and the case is not released. A normal confirm lands
   on the case board with the green dropped line, and the other detective is told a reason that names nobody.
   Mark one void upheld: it leaves the list to review and shows under Upheld, and a second reviewer
   clicking Mark Upheld on a stale screen is refused. Reinstate the charge void: the points are back
   with today's date. Reinstate the case void: it is
   back in `/hs search` as `COLD`. Void another case and Delete it with `admin.tools`: it leaves the
   list and the database. Without `admin.tools`, Delete is absent. Restart: no voided case loads.

**Not yet checked in game** (added 2026-11-18, with the guns-in-duels fixes and V9):

- **Duel with guns.** Two players `/duel`, one shoots the other dead with a WeaponMechanics gun: no
  case opens, no kill counts, and the duel ends. The same with the victim beaten down and finished
  by a fall or a zombie. A duellist's wolf landing the kill opens no case either.
- **Own grenade.** A player hit by somebody, who then dies to their own grenade inside thirty
  seconds: no case.
- **Swing with a gun in hand.** Left-click a player while holding a gun that has no melee: no
  "attacked you" notice, and nothing in a later case's hit list.
- **A creature's last blow.** Beat a player to their last heart and let a zombie finish: a case
  opens against the player who did the damage. Tap a player who then walks off a cliff: no case.
- **Stepping in.** With `allow-defending-others` on, a player inside the notice radius who is told
  and kills the attacker gets no wanted point; one outside it, who was not told, does.
- **Told again after dying.** With an attack still going, a bystander who was told dies and comes
  back: the attacker's next blow tells them again. Kill the attacker without that second telling (stay
  out of the radius) and the wanted point stands; with it, none.
- **Order after a restart.** Two players trade blows inside one second and one dies. Restart, open
  the case: the self-defence verdict and the replay agree with what happened.
- **Victim on a hand-filed point.** File a point with `/wanted create` naming a victim: the entry
  screen shows `Victim: <name>`. After a restart on a database with old `Victim: name` notes, the
  console lists each name given its account, and the entry screen still shows the victim.
- **A pet's kill.** Set a tamed wolf on a player until it kills them: the case names the owner, the
  suspect screen counts the wolf's bites as theirs, and the replay still shows the wolf. Punch
  somebody's wolf until it kills you: its owner gets no wanted point. A killing by the wolf alone
  opens a case with a "Tuft of fur" clue.
- **The clue search.** First, brush one clue all the way out and confirm the item drops: the break guard
  cancels every `BlockBreakEvent` on a clue's block, and this holds only while the last stroke fires
  none. Then two detectives on one case: the second sees no Start Search and is told who is
  searching. A third player with a brush and a pickaxe at the scene: the brush starts nothing, the
  pickaxe breaks nothing, and no item drops. The searcher brushes a clue out: the item drops for them
  alone. Let a search time out with a clue lying on the ground, after walking through a portal: the
  clue is gone. Pause and resume a search with `/hs admin minigame`: the detective is told each
  time. Cancel a search after brushing one clue out and start it again: the cancel took the item back, so
  every clue is buried again. Brush one out, put it in a chest, cancel and start again: the search
  does not start, and names the clue to bring. Take it out of the chest and start again: that clue is
  counted and no block is buried for it; the others are, and the progress for the corpse and that
  clue comes in one message. A clue in a shulker box or a bundle you carry counts as brought. Lose a
  brushed clue in a way the server does not report, such as `/clear`, then run
  `/hs admin investigation unbrush <case> <you>`: the clue is cleared and the next search buries it
  again. Throw one into lava while the search runs, then win it: no points are taken off. Hand a
  clue you brushed to a co-detective, and cancel their search: the clue is taken back from you, not
  them. Brush every clue out, put them in a chest, cancel, take them out and
  start again: the detective is told they already have every clue, and the search ends won. Brush a
  clue out and chest it, then run `/hs admin investigation clues <case>` as staff, with the inventory
  full so the copies drop, and let them despawn: the detective's clue stays brushed.
- **Bare hands.** Kill a player with an empty hand: a case opens, with a "Chipped tooth" clue.
- **Fight notices for a pet and TNT.** Punch a player, then set your wolf on them: one "started a
  fight" notice, not two. Set the wolf on them first: you are told your wolf started a fight, they
  are told "<you>'s Wolf is attacking you", and players nearby are told the same name. Light TNT
  beside a player: both are told, with "using explosives".
- **TNT.** Light TNT beside a player with flint and steel and kill them: a case opens naming you,
  with a "Scorched fragments" clue at the scene, and the kill counts toward your limit. Kill yourself
  with your own TNT: no case. A player who walks onto a pressure plate wired to TNT: no case.
- **An outsider in a duel.** Two players `/duel` and trade blows; a third kills one of them. The case
  names only the third. Let the duel run out mid-fight and carry on: blows after it ended are charged.
- **A duel's first blow.** In a duel, let the other player hit first. After the duel ends, kill them
  without being hit again: it is not self-defence, and you get the wanted point.
- **Offline notice by Discord.** With PlayerNotifications 1.5 and its Discord module, let a case go
  cold while its detective is offline and has Discord linked: the DM arrives at once, and nothing
  is pushed again when they join. A detective with no Discord link gets it on join, as before.
- **A duel ends on any death.** In a duel, jump off a cliff, or let a third player kill you: both
  duellists are told the duel is over because one of you died, and a kill between them after the
  respawn opens a case. Killed by the other duellist: the "ended with a death" line, as before.
- **Indirect kills.** Kill a player by hitting an end crystal beside them, by Channeling lightning in
  a storm, and with a lingering Harming potion: each opens a case naming you and counts toward your
  kill limit. Inside a duel, each opens no case. Drop an anvil on a player: no case, as before.
- **A long burn.** In a duel, hit the other player once with a Fire Aspect II sword and let them
  burn to death: no case opens, the duel ends with the "ended with a death" line, and the case-free
  kill does not count. Outside a duel the same kill opens a case naming you, with the burn listed
  as your hits.
- **Wither and poison.** Kill a player with a tipped arrow or a splash potion of each: the case
  names you and the suspect screen counts the effect's damage as yours. Drink milk mid-effect: what
  hurts them after is not yours.
- **Audit.** `/hs admin audit` from the console: a summary, the report in the plugin's folder
  (`audit-report.tsv` unless `audit.report-file` in `config.yml` names another), and nothing
  changed. `/hs admin audit apply` as a player with `void`: each case and point
  it lists appears in `/hs voided`, fines are cancelled or refunded, and a player jailed only for a
  voided point is released. Reinstate one of each. A second `apply` while one runs is refused.

### What is deliberately not automated

- **Booting the plugin under a mock server.** `onLoad` calls WorldGuard and packetevents statics that
  no mock provides, and `onEnable` disables the plugin without a database. Making that testable means
  restructuring startup on a live plugin, which is a larger bet than the coverage is worth.
- **The soft-dependency matrix.** Ten optional plugins is 1024 arrangements. The four profiles above
  are the reasonable slice.
- **CRUD for all 22 tables.** The repositories come from one generator; covering every table tests
  the generator.
- **Another plugin's view of the api.** `ApiRegistrationTest` holds where `registerApi` is called,
  and the live run holds that it logged its line. Nothing loads the service from a second plugin, so
  that `load(HomelandSecurityApi.class)` is null before the line and works after it is unchecked.
  To check by hand, a throwaway plugin with a soft depend on HomelandSecurity that loads the service
  in its own `onEnable` (expect null) and on `ServiceRegisterEvent` (expect every getter to answer).
