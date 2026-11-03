# Testing HomelandSecurity

Two halves. `./gradlew build` covers what a machine can check; the rest needs a server and a person,
and this file says which is which so neither gets assumed.

## Automated

`./gradlew build` runs everything. Seconds, unless Docker is running.

| What | Covers |
|---|---|
| Rule tests | Who a case blames, whether a killing was self-defence, how a victim died, whether a stored row survives the round trip |
| `wiring/` | Dialog buttons, every shipped config file against its type, schema drift, migrations, permissions, soft-dependency class loading |
| `internal/data/config/yaml/` | Seeding a missing file, adding a new key as text with its comment, blank settings surviving, refusing one bad value |
| `database/` | The migrations and the generated DDL against a real MySQL, via Testcontainers |

The `database/` tests **skip themselves when Docker is not running**. That is deliberate — the suite
stays usable on a machine without it — but it means a green local build does not prove the
migrations work. CI has Docker, so they run there.

## Manual

Some things no test will ever reach: packet-level brushable animation, NPC visibility, dialogs
actually rendering, Bedrock clients, and the combinations of ten optional plugins.

### Setting up

```
./gradlew runServer
```

This downloads WorldEdit, WorldGuard, packetevents and WeaponMechanics and accepts the EULA first.
The plugin seeds its config files out of its jar on the first boot and adds new keys to existing
ones on every later boot, exactly as it does on a real server. `./gradlew stageGameConfig` throws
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
   and `schema_version` holding the newest migration.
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
5. **Dialogs.** Open all 36. No button should do nothing. `DialogWiringTest` proves each has an
   action wired; only a person can see whether the action is the right one, and whether a locked
   button explains itself instead of failing into a chat box the dialog is covering.
6. **Full loop.** Crime, crime scene, clue minigame, investigation, suspect, solve, wanted level,
   jail, bail or surrender, release.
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
   case opens, and solving it gives C no wanted point and C's kill-limit count does not move. Deny
   `police-murder-cases` on a region and kill somebody inside it: no case, no kill counted, and
   nobody is told they may defend anyone. `/duel` a player, accept from the chat buttons, and kill
   them: no case, and the duel ends. Start another, let it run to its warning and then its end, and
   kill after that: a case opens. A third player killing a duellist mid-duel opens a case.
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

14. **Hazards.** Three players, somewhere high with lava nearby. Fish a player off a ledge so the
   landing kills them: a case opens naming the fisher, its cause of death reads "Knocked into a
   hazard", the attack log opens the landing and names the fall and the fishing rod, and the
   fisher's kill-limit count goes up. In the fisher's pause menu, Statistics shows one more
   player kill. Note what the chat death message says - it is Minecraft's own. Repeat with a wind
   charge at their feet, and with a snowball into lava; let one burn to death a few seconds after
   climbing out. Then the ones that must name nobody: punch somebody, wait three seconds, have them
   walk into lava; fish somebody along flat ground and have them walk off a cliff ten seconds
   later; punch somebody who then launches themselves with their own wind charge. A launches B and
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

### What is deliberately not automated

- **Booting the plugin under a mock server.** `onLoad` calls WorldGuard and packetevents statics that
  no mock provides, and `onEnable` disables the plugin without a database. Making that testable means
  restructuring startup on a live plugin, which is a larger bet than the coverage is worth.
- **The soft-dependency matrix.** Ten optional plugins is 1024 arrangements. The four profiles above
  are the reasonable slice.
- **CRUD for all 22 tables.** The repositories come from one generator; covering every table tests
  the generator.
