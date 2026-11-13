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
| `database/` | The migrations, the shipped DDL and the mappers against a real MySQL, via Testcontainers |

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
   place of Decline.
   **Replay** (`/hs replay`): pause, direction, camera, watch from a player, stop and speed all work
   from the screen. **Settings** (`/hs settings`): Save stores each checkbox and the status line names
   what changed; consent changed during a fight is refused, in red, first. **Voided** (`/hs voided`):
   it opens on the voids to review, oldest first. **Admin Tools** (Home, with `admin.tools`): Reload reports its result in green; Scanners lists, adds the block you look at and
   removes with a confirmation; Minigames and Missed Shots show the same as their commands. A wanted
   charge shows Delete Charge to an admin, with the same preview `/hs admin wanted delete` prints.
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
   Mark one void upheld: it leaves the list to review and shows under Upheld, and a second reviewer
   clicking Mark Upheld on a stale screen is refused. Reinstate the charge void: the points are back
   with today's date. Reinstate the case void: it is
   back in `/hs search` as `COLD`. Void another case and Delete it with `admin.tools`: it leaves the
   list and the database. Without `admin.tools`, Delete is absent. Restart: no voided case loads.

### What is deliberately not automated

- **Booting the plugin under a mock server.** `onLoad` calls WorldGuard and packetevents statics that
  no mock provides, and `onEnable` disables the plugin without a database. Making that testable means
  restructuring startup on a live plugin, which is a larger bet than the coverage is worth.
- **The soft-dependency matrix.** Ten optional plugins is 1024 arrangements. The four profiles above
  are the reasonable slice.
- **CRUD for all 22 tables.** The repositories come from one generator; covering every table tests
  the generator.
