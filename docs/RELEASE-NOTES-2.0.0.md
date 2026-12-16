# HomelandSecurity 2.0.0

2.0.0 is a major version. Upgrading needs an operator: the first boot renames every table, and one
staff command takes its arguments in a new order. Read "Before you upgrade" first.

## Before you upgrade

- **Back up the database.** The first boot of 2.0.0 runs migration V10. V10 renames every table to
  PascalCase (`Fight`) and every column to camelCase (`fightStartEpochMs`). It changes names only:
  no row is read or written, and no type, key or index changes. Each table is renamed in two guarded
  steps, so a boot that stopped halfway is finished by the next one.
- **Migration V11 makes five columns `NOT NULL`**: `Investigation.investigationType` and the three
  coordinates and the world of `InvestigationScannerLocation`. Production holds no NULL in them. If a
  database does, V11 refuses to run, the plugin does not start, and the console names the column and
  how many rows. Nothing is changed. `docs/database/V11.md` has the query that finds the rows. MariaDB
  may rebuild `Investigation` to change a column, so expect a delay on a large table, and measure it on
  a restored copy first. To undo V11 alone, follow `docs/database/V11.md`: the five `MODIFY ... NULL`
  statements, then `DELETE FROM homelandsecurity_schema_version WHERE version = 11;`. Do not run
  `docs/database/V10-rollback.sql` for that: it also undoes V10, which is only for going back to a jar
  from before 2.0.0.
- **Migration V12 adds `Attack.attackerLife` and `Attack.victimSideLife`** (both `INT NULL`). A life
  is a number: how many times that player had died since the server started. The first is the life of
  whoever answers for a hit that its harm was begun in; the second is the life of whoever's side the
  hit is on that it lands on. It also adds `StepInNotice.attackerLife`, `victimLife` and
  `bystanderLife` (`INT NULL`), the life of each of the three a notice was told in, and widens
  `StepInNotice`'s primary key to take `toldAtEpochMs`, so a bystander told twice of the same attack
  keeps both notices. Every hit and notice already stored is NULL in these: not recorded, and judged
  as it always was. Nothing is backfilled. `docs/database/V10-rollback.sql` undoes V12 first: it
  deletes the later tellings of a bystander told twice of the same attack, keeping the earliest of
  each, since the narrower key allows only one, then narrows the key back to
  `(investigationUuid, attackerUuid, victimUuid, bystanderUuid)` and drops the five columns, then
  undoes V11 and V10.
- **The way back is a script.** A jar from before 2.0.0 cannot read the new names. To go back, stop
  the server and run `docs/database/V10-rollback.sql` by hand. It undoes V12, lets the five V11 columns
  be NULL again, renames everything back and makes the database forget every step from V10 on. It is safe to run twice, and against a V10 that only half finished.
- **The version table is renamed too.** The migrator kept its version in `schema_version`. It is now
  `homelandsecurity_schema_version`, so two plugins in one database cannot read each other's version.
  The old table is taken over only when this plugin's own tables are beside it and its highest
  version is below V10. Otherwise it is left alone, and the console says so. Where both tables
  exist, nothing is touched.
- **`jail-sentence-menu.yml` lost `not-serving-minimessage`.** The reply `/hs sentence` gives for a
  player with no active sentence is now the `messages.yml` line `sentence.not-serving`. If you
  changed or blanked `not-serving-minimessage`, make the same change to `sentence.not-serving`.
  The player's name there is `<prisoner>`, not `%player_name%`. A file that still has the old key
  loads, and the key is not read.
- **`murder-clue-capture-minigame.yml` lost `show-clue-particles`, `clue-particle-type`,
  `cancel-on-leave-scene` and `message-leave-warning`.** Nothing read them, so they never changed
  anything. A file that still has them loads, and they are not read.
- **`dropped-status-minimessage` moved.** It was in
  `game-config/menu-config/investigation/murder-investigation-detail-menu.yml` and is now in the new
  `game-config/menu-config/investigation/drop-case-confirm-menu.yml`, because dropping a case now asks
  first. A customised, translated or blanked value in the old file is no longer read: copy it to the
  new file's `dropped-status-minimessage`.
- **`drop-investigation-button-tooltip-minimessage` is renamed** to `drop-button-tooltip-minimessage`,
  in `game-config/menu-config/investigation/murder-investigation-detail-menu.yml`, because its text
  changed: Drop asks first now, and every detective on the case loses it. A customised, translated or
  blanked value under the old name is no longer read: copy it to the new name.
- **`row-minimessage` in `game-config/menu-config/investigation/emergency-calls-menu.yml` is renamed**
  to `call-row-minimessage`, because its text changed: each row now ends with the report's reference,
  which `/hs emergency view` takes. A customised, translated or blanked value under the old name is no
  longer read: copy it to the new name and add `%report%` where you want the reference.
- **Many config keys were renamed in 2.0.0, and a renamed key does not carry your value.** A file
  you changed or blanked keeps the old key, which nothing reads now. The new key takes the shipped
  text. If you customised an old key, or blanked it to switch the line off, make the same change to
  the new key. A blank is how a line is switched off, so a blanked key you leave alone comes back on.
  The old key, then the new one:
  - `admin-tools-menu.yml`: `reloaded-status` is `reloaded-result`.
  - `investigation-scanner-main-menu.yml`: `carried-evidence-header-mini-message` is
    `carried-evidence-header-line`. Blank, it hid the carried-evidence line.
  - `investigation/audit-entry-menu.yml`: `title-subject` is `title-subject-line`.
  - `investigation/case-admin-clues-menu.yml`: `given-status` is `given-result`.
  - `investigation/delete-case-confirm-menu.yml`: `info-text-minimessage` is `info-line`,
    `records-text-minimessage` is `records-line`, `kept-jailing-line-minimessage` is
    `kept-jailing-entry`, `deleted-status-minimessage` is `deleted-result`.
  - `investigation/delete-voided-case-confirm-menu.yml`: `info-text-minimessage` is `info-line`.
  - `investigation/reinstate-void-confirm-menu.yml`: `info-text-minimessage` is `info-line`,
    `charge-line-minimessage` is `charge-entry`, `reinstated-status` is `reinstated-result`.
  - `investigation/remove-detective-confirm-menu.yml`: `info-text-minimessage` is `info-line`.
  - `investigation/set-progress-menu.yml`: `info-minimessage` is `info-line`.
  - `investigation/void-case-confirm-menu.yml`: `info-text-minimessage` is `info-line`,
    `kept-jailing-line-minimessage` is `kept-jailing-entry`, `voided-status-minimessage` is
    `voided-result`.
  - `investigation/void-detail-menu.yml`: `body-minimessage` is `body-line`,
    `charge-line-minimessage` is `charge-entry`, `records-cleared-status` is `records-cleared-result`.
  - `investigation/voided-list-menu.yml`: `matches-text-minimessage` is `matches-line`.
  - `jail/processing-list-menu.yml`: `distance-text` is `distance-entry`.
  - `record/delete-charge-confirm-menu.yml`: `info-minimessage` is `info-line`,
    `kept-jailing-minimessage` is `kept-jailing-entry`, `deleted-status` is `deleted-result`,
    `kept-jailing-status` is `kept-jailing-result`.
  - `record/player-action-confirm-menu.yml`: `body-minimessage` is `body-line`, in each of the
    `track`, `stop-track`, `clear-wanted`, `forgive` and `release` sections.
  - `record/player-debts-menu.yml`: `owed-minimessage` is `owed-line`.
  - `record/player-file-cases-menu.yml`: `count-minimessage` is `count-line`.
  - `record/void-charge-confirm-menu.yml`: `effect-points-line` is `effect-level-line`,
    `effect-kept-line` is `effect-kept-entry`.
  - `scanner-list-menu.yml`: `info-minimessage` is `info-line`, `look-at-block-status` is
    `look-at-block-result`.
  - `notification-config/jail-notifications-config.yml`: `belongings-confiscated-minimessage`,
    `belongings-returned-minimessage` and `belongings-forfeited-minimessage` are
    `belongings-confiscated-line`, `belongings-returned-line` and `belongings-forfeited-line`. Blank,
    each switched off a property-room line.
  - `tool-configs/scanner-analysis-config.yml`: `actionbar-minimessage` is `actionbar-line`. Blank, it
    hid the analysis bar.
  - `player-tracking-config.yml`: `actionbar-broken-minimessage` is
    `actionbar-broken-line`. Blank, it let a sneaking or invisible target avoid the broken compass, so
    blank the new key too.
  - `murder-clue-capture-minigame.yml`: `message-paused` is `message-paused-by-staff`, with new
    text: only staff pause a search.
  - `messages.yml`: `reload.finished`, `investigation.list-total`, `admin.minigame.list-total`,
    `admin.wanted.charge-delete-preview`, `admin.wanted.charge-deleted`, `admin.wanted.kept-jailing`,
    `admin.audit.summary`, `admin.audit.nothing`, `admin.audit.settled`,
    `admin.investigation.delete-warning`, `admin.investigation.delete-records-preview`,
    `admin.investigation.delete-kept-jailing`, `admin.investigation.records-erased`,
    `admin.investigation.clues-given`, `jail.cuffed`, `search.clues-unreachable-granted` and
    `fight.started-victim-shot` each gained `-line` (`fight.started-victim-shot-line`). `jail.contact-staff`
    is `jail.ask-staff-line`.
  - `messages.yml`: `tracking.target-lost` is gone, because a track no longer ends when its target
    logs out. `tracking.target-offline` is sent once when they log out and the track is held, and
    `tracking.target-back` when they return. If you customised `target-lost`, or blanked it to switch
    the line off, make the change to both new lines.
  - The Discord `charge-voided` body cannot be renamed, since a webhook's `body` key is the event's
    own. It reads "A charge on **player** was voided by staff. Wanted points it carried: 3." now, in
    place: a file that changed it keeps its text, and its "1 wanted points" with it.

## For server operators

### Commands

- **`/hs admin wanted <player> add <points> <minutes> <fine> [reason]`** takes the fine as a number,
  before the reason. Write `0` for no fine. The fine used to be a `--fine` flag. It is required: a
  number before the reason could not be told from a reason that starts with one. A fine too large to
  hold is refused as it is typed.
- **The commands now run on Paper's own Brigadier.** The Cloud command library is gone from the jar.
  Every command, permission and tab completion is the same, with three differences a player can see:
  - `/hs track off`, `/hs processing gps off` and `/hs emergency open` are now offered by tab
    completion. They always worked.
  - An unknown case answers `No investigation matches F000-0000.` under the plugin's prefix. Cloud
    wrote `Invalid command argument: ...`.
  - A word that is not one of a command's choices, or not a length of time, is answered by the
    plugin in its own words when the command runs.
- `/hs help` lists a command that needs several permissions, and the replay camera commands, only to
  somebody who may run them.
- **`/hs emergency view` takes a report's reference** as the list shows it, such as `EB7C-73E3`, in
  any case, and offers the references on file as it is typed. It took the report's full id, which no
  line and no screen shows. A full id still works.

### Config files

- **The plugin never writes your config files.** It copies a file out of the jar only when the file
  is missing. Before, every load wrote the keys a new version added into your files.
- **A key your file lacks is read from the shipped file.** The console warns once per file and names
  the keys. A reference copy of every shipped file is rewritten under `defaults/` on every load, so
  `diff defaults/x.yml x.yml` shows what a version added, with the comment that explains it.
- **A key written with nothing after it is your blank, not a missing key.** It reads as an empty
  string or an empty list, which is how a template or a sound is switched off. It is never filled
  from the shipped file.
- **An unreadable `config.yml`, `messages.yml` or `police-regions-config.yml` stops the plugin from
  starting.** The console prints one line naming the file, the reason and where the shipped copy is.
  An unreadable file is one that is not valid YAML, or not UTF-8. Before, an unreadable `config.yml`
  was replaced by the shipped values, and the plugin started against the default database. A missing
  file is still copied out of the jar, as on a fresh install.
- **A failed `/hs reload` changes nothing.** Every file is read first, and stored only when all of
  them read. If one fails, the settings and messages in force before the reload stay. `/hs reload`
  says nothing was changed, and lists each file with its reason. The Reload button on Admin Tools
  shows the first failed file on its own screen.
- A value of the wrong type, such as a word where a number goes, still uses the shipped value for
  that one key, and the console names it.
- **`fight.started-attacker`, `fight.started-attacker-shot` and `fight.started-attacker-unarmed` in
  `messages.yml` are now `fight.attacker-started`, `fight.attacker-started-shot-line` and
  `fight.attacker-started-unarmed`.** They tell the attacker "using your bare hands" where they said
  "their". A server that changed the old lines keeps them in its file, unread: copy the change to the
  new keys.
- **`bail-config.yml` lost `amount-decimals` and `currency-symbol`.** Bail is now written by the
  economy that charges it, with two decimal places when there is no economy. A file that still has
  the two keys loads as before. An old template's `%symbol%` reads as nothing.
- Bail and payouts are rounded once, half up to whole cents, where they are worked out. The amount
  shown is the amount charged.
- **`debt.list-header` is removed from `messages.yml`.** Nothing read it.
- **`display-config.yml` names each kind of attack.** The attack rows on `/hs admin audit`'s entry
  screen read a configured label, such as `Weapon blow` or `Bare hands`, where they read a Java class
  name such as `WeaponAttackDtoImp`. The keys are `attack-type-melee`, `-projectile`, `-firearm`,
  `-unarmed`, `-bite`, `-explosive`, `-creature`, `-anonymous-melee` and `-anonymous-projectile`.
- **The two evidence screens' `%clue_type%` reads `Item` or `Body`**, from the new `clue-type` key in
  `investigation-item-clue-menu.yml` and `investigation-corpse-clue-menu.yml`. It read a Java class
  name. No shipped line uses it.
- **`config.yml` has `display.console-name` and `display.system-name`.** A screen that says who
  did something shows a staff member by name, the console as `console-name` and what the plugin did
  by itself, such as a wanted point for a solved case, as `system-name`. It used to show the audit
  trail's own wording: `player:Steve`, `admin:console`, `system:case-solved`.
- The audit report's file name (`audit.report-file` in `config.yml`) must be a plain name: letters,
  digits, dots, dashes and underscores. It is always written in the plugin's folder.

### Console

- Console lines go through the server's own logger as plain text, with no colour. The words, the
  `[Prefix]` tags, the levels and `logging.level` are as they were.
- A failure is logged with its exception. An expected one that repeats, such as Treasury refusing a
  fine, is one line, with its trace only at the most verbose level.

### Gameplay

- **A swing a shield or Resistance stopped is in the case file**, as a swing that did not land. It is
  never a share or a killing blow. Before, it was written nowhere, so a player who blocked a blow and
  then killed their attacker read as the one who struck first.
- **A scene's evidence puts blows that landed first, the killer's turn first of all.** A blocked
  swing or a missed arrow leaves evidence only for a player whose landed blows left no clue, after
  every landed blow's; the killer's miss counts as their turn when it is all they left, so the rod of
  somebody who fished a player off a ledge is never cut from a full scene.
- **An arrow that lands after its archer left the world** is laid at the scene as the bow and the
  arrow, and told as a shot. It used to be laid as explosives.
- **Thorns is its wearer's, and no swing.** It used to be written as a swing of whatever the wearer
  held, and laid at the scene as a weapon. It now leaves no evidence.
- **A scene takes each player's evidence in turn, the killer's first.** Four swings of one player's
  sword used to fill a scene, and the player who then killed the victim left nothing to find.
- **A near miss with an arrow is measured from the bow**, not from where the arrow was at the start
  of each tick. An arrow over five heads is noticed for each of them, and a miss says how far away it
  was fired from.
- **A shot keeps who fired it.** An arrow that lands after its archer logged out is still theirs, with
  the bow and the arrow. A crossbow's rocket is kept as evidence, and a splash potion that burst on the
  floor is still read for what was thrown and from where.
- A fight opened by a poison, a burn or a shot with nothing known of what fired it no longer says
  "using their bare hands".
- **A death in a brawl leaves the others in their fight.** It used to take the fight with it,
  so the others were out of combat at once, the next blow between two of them was read as the first,
  and somebody who beat a player to their last heart and then died was not named when a creature
  finished that player. The fight goes on without the hits of lives that are over on both ends, so a
  brawl through many deaths does not store its whole history again with each case, and a fight whose
  deaths open no case does not keep every hit it ever saw.
- **A fight is judged by lives.** Each hit now says which life of each side it is of. A burn somebody
  lit, an arrow in flight, lit TNT or a potion cloud can still hurt after they have died, and that harm
  is of the life it was begun in. While a player is dead, their pet bites and is struck for the life
  that ended; once they are back, or while they are only offline, for the present one.
  - Self-defence judges the killer, and anybody else who took part, in every life of theirs whose
    exchange with the deceased was still going, and clears them only if they were defending in each.
    Somebody who opened on the deceased, died, and was attacked by them in the life they came back to
    is not cleared: dying does not wipe out who started it.
  - Dana opens on Bob, Bob sets her alight, Dana kills Bob, and his fire burns her to death, or does
    most of her harm before somebody else finishes her: Bob was defending himself, so he gets no
    wanted point for it and it is no kill against him for the kill limit. Had Bob opened on Dana, he
    would get both. Either way the burn is still his blow and his share, and he is named for it.
  - In a fight recorded by this version, blame and the kill credit count only the hits on the life the
    killing blow ended, so hits from before a death the fight does not hold - somebody's own TNT - no
    longer count toward a later one.
  - A bystander told they may step in is told so for the life they are in. One who dies and comes
    back while the same attack is still going is told again by its next blow; stepping in without
    that telling defends nobody. A defender who stepped in while told and then died is still cleared
    for what they did in that life.
  - Being told is a promise the rule keeps: a bystander is told they may step in only when, told and
    striking the attacker down at that moment, they would be cleared, and never while trading blows
    with the attacker or with the one attacked. Somebody who opened on the attacker,
    died and came back while that exchange is still going is not told. The player attacked is told
    "You may defend yourself" on the same terms, and otherwise only that they are being attacked (a new
    line, `fight.started-victim-no-promise` in `messages.yml`).
  - A fight knows of every death of a player in it, their own TNT and a death somewhere else
    included: harm they left behind is not taken as of their next life, even where it lands in a fight
    of its own; it starts no fight, tells nobody, holds only the one it lands on in combat, and their
    next blow is told as a first blow.
  - Harm left behind starts no fight and tells nobody of one. It holds the one it lands on in combat,
    and not the one who left it, back in a life of their own. A fall, or lava and its burn, after
    somebody was knocked is of the life of the knock: an arrow, lit TNT or a wind charge that sent
    them over after its author died is harm left behind as well.
  - A pet does not die with its owner. Where a wolf's fight with somebody is still going when its
    owner comes back, within one lull of the window, the owner's two lives are one exchange with
    them: whoever opened the wolf's fight opened it, whichever blow lands first after the owner is
    back. Bob's wolf bites Dana while Bob is dead, she strikes it, and Bob, back, kills her: if Bob or
    his wolf opened on her, he is not cleared; if she opened, he is. The blow that carries a wolf's
    fight on tells nobody as a first blow, and the owner, back, is in combat by it. A wolf's fight
    with somebody who has died since carries nothing on, and a lawful bite, inside a duel, carries
    nothing on either.
  - Harm a player began on the tick they were killed - a Fire Aspect blow, an arrow, lit TNT - is of
    the life that ended.
- **No stored case changes its self-defence verdict because of lives.** A hit stored before 2.0.0
  says nothing of its life, and a fight of such hits is cut only at the deceased's earlier death, as
  before. Only fights recorded from this version on are judged by lives. Other changes on this
  version still reach stored cases when they load: somebody hitting the player they say they defended
  is not cleared as that player's defender, and the case file and its participants start after the
  victim's earlier death in the same fight.
- **Somebody killed where it opens no case starts afresh**, as after a death that opens one: the next
  blow on them is told as a first blow, to them and to whoever is near enough to step in.
- **The first blow after a duel ends is told as a first blow**, to the player struck and to whoever
  is near enough to step in. A player is out of combat from their own death, so somebody killed under
  consent can withdraw it once they are back.
- **Drop asks first.** A detective's Drop on the case screen opens a confirmation, as Void and Delete
  do, since dropping loses their progress. New file:
  `game-config/menu-config/investigation/drop-case-confirm-menu.yml`.
- **The reasons a detective is given when a case is taken off them are settings.** They were written
  in the code. `dropped-reason`, `last-detective-removed-reason` and `inactivity-reason` are in
  `game-config/notification-config/detective-notifications-config.yml`, beside the line that says
  them. `inactivity-reason` now gives the limit as a length of time (`48h 0m 0s`), not in hours.
- **`homelandsecurity.emergency.view` opens the Emergency Calls list** (`/hs calls`,
  `/hs emergency list` and Home's button), as `detective` does. It used to open only
  `/hs emergency view`. Claiming a call still needs `detective`. A detective may now use
  `/hs emergency view` as well, and each row of the list shows the report's reference that it takes.
- **A jail time typed into a form is capped.** The charge form refuses more than
  `max-jail-time-hours` in `jailing-config.yml` (72 as shipped; 0 for no limit) for one wanted point.
  The jailing form takes what the suspect's outstanding charges add up to, however long, and refuses
  only a longer time the officer types: a form never refuses what it put in the box. The total is
  worked out again when the form is sent, so charges filed while it sat open count. When the suspect's
  record could not be read the box opens empty, and the officer is held to `max-jail-time-hours`. A
  `jail-time-initial` in `wanted-create-menu.yml` longer than the limit becomes the limit on the charge
  form, so a longer time up to it is taken as well. A limit longer than the box can read (365000
  days) is held to that. Staff with
  `homelandsecurity.admin.tools` are not held to it, so Adjust Sentence, an admin's screen, has no
  limit. A negative `max-jail-time-hours` is a mistake, not "no limit": it takes the shipped value,
  with a warning. The time box's label names the limit for an officer held to it
  (`time-input-capped-label` in `jail-confirm-menu.yml`, `jail-time-capped-label` in
  `wanted-create-menu.yml`), and a refusal adds `max-jail-time-note` where its line has
  `%max_note%`; staff with no limit see neither. The refusal lines are under new keys:
  `time-refused-result` in `jail-confirm-menu.yml` and `jail-time-refused-result` in
  `wanted-create-menu.yml`. The old keys are no longer read.
- **The charge form warns when fines are switched off**: when fines are switched off in
  `fines-config.yml` (`filed-fines-off-result` in `wanted-create-menu.yml`), the line is shown as a
  warning and says the fine is levied only if fines are switched on before the jailing. It used to say
  the fine was filed, and at the jailing it came to nothing without a word. Without Treasury a fine is still levied
  and owed, and collected once Treasury runs, so the form says it was filed. Switching fines on is not
  all a fine needs: the jailing must also name a government to pay it to, the jail region's flag or
  `default-fine-government` in `fines-config.yml`. Without one the fine is dropped at the jailing with
  a warning in the console, and the form cannot know which jail it will be.
- **A count agrees with its noun**: "1 wanted point", "2 wanted points". A template writes
  `%count_s%` beside `%count%` (`<count_s>` beside `<count>` in `messages.yml`) for the s of a
  plural. Fifty lines use it, each under a new key, so a server that changed the old line keeps it
  in its file unread: copy the change to the new key. That holds for a line switched off by leaving
  it blank: a server that blanked `actionbar-minimessage` in `scanner-analysis-config.yml` to hide the
  analysis bar blanks `actionbar-line` now. A key new in this release is named for what
  the text is: `-line` for a whole line, `-entry` for one item's part of a line or list, `-result`
  for the line an action ends on, `-note` for a part put into a line once, `-label` for a label.
  The voided, reinstated and cleared lines count wanted charges, as the case does. The Discord
  `case-voided` body now reads "Charges taken off the records: 3." in place, since a webhook's
  `body` key cannot be renamed and Discord has no plural s.
- **Two chat lines carry the POLICE prefix**, under new keys: `jail.ask-staff-line` in
  `messages.yml`, and `/hs sentence`'s answer for somebody serving nothing (`sentence.not-serving` in
  `messages.yml`). A step's announcement no
  longer ends in a space where it has no link. The charge form takes any zero for no jail time
  (`0m`, `0h 0m`), as it took `0`.
- **A bed or respawn anchor somebody set off, and an anvil or dripstone somebody dropped, are
  theirs.** The server names nobody for these, so each was a way to kill with no case and no kill
  counted. A blast is written as TNT somebody lit is. A falling block is whoever placed it in the air
  or broke what held it; one a piston, redstone or an explosion dropped is still nobody's.
- A pet's bite that a shield stopped is in the case file as a bite that did not land, as a player's
  blocked swing is. Two beds or anchors set off on one tick are each their own clicker's. A blast the
  server gives no place for is nobody's.
- **Somebody who was hitting the player they say they defended is not cleared as a defender**,
  whatever a stored notice says. Such a notice is no longer sent, but a fight stored before it was
  stopped can hold one. This changes the verdict on such old cases when they load;
  `/hs admin audit` finds the wanted points it affects.
- **Track is offered only where a track can start**: the player is online and tracking is on. A
  blank `actionbar-minimessage` in `player-tracking-config.yml` now switches tracking off whole, as
  its comment says: nobody is offered Track, no track starts, and a reload that blanks it ends the
  tracks running. It used to hide the bar and nothing else. A broken compass (a sneaking or invisible
  target) sends `hidden-value` (`???` as shipped) in place of the heading, distance and height, the
  same text for each so its length gives nothing away, which a modified client could read off the
  line before. The officer's own facing stays real, and is drawn plainly: the broken line is now
  `actionbar-broken-line`. A server that changed `actionbar-broken-minimessage` copies the change
  to it. One that blanked it, so a sneaking or invisible target did not break the compass, must blank
  `actionbar-broken-line` too, or the evasion comes back. A reload that switches tracking off ends
  each running track and tells its officer.
- **A target who logs out no longer ends a track.** The track is held: the bar clears, the officer is
  told once (`tracking.target-offline`), and the compass picks up the trail when the target is back
  (`tracking.target-back`). A detective's step bar shows while a track is held. `/hs track cancel`
  and a reload that switches tracking off still end a held track.
- **A track ends when its officer may no longer track.** An officer who loses
  `homelandsecurity.officer` has their track ended, a held one included, and is told once
  (`tracking.no-longer-officer-line`). It used to go on until they cancelled it.
- **A prisoner freed by a voided or deleted case or wanted point is told they may go.** Nothing is
  announced. `jail.released-erased` says what they were jailed for was taken off their record.
  `jail.released-time-removed` is for a jailing that stays because it also covered other wanted
  points, when taking the case's time off leaves nothing to serve. A prisoner who is offline gets the
  line in their PlayerNotifications inbox, or else their EssentialsX mail. With neither installed,
  they are not told.
- **Handcuffs and pepper spray need `homelandsecurity.officer`**, as the baton and the taser do.
  Anybody holding cuffs could cuff anybody and free another officer's prisoner. A cuffed player
  cannot use a tool, and a prisoner is told when an officer takes the cuffs off. A tool is called by
  the name in its file, not by its key. New lines in `messages.yml`: `tool.baton-no-permission-line`,
  `tool.cuffs-no-permission-line`,
  `tool.pepper-spray-no-permission-line` and
  `tool.cuffed-cannot-use-line`. The officer holding a prisoner can uncuff them without the node. A tool has one name
  everywhere, `tool.name()` in the api included. Cuffing and uncuffing run on the main thread. A
  refusal is sent for a click that uses the tool, such as a right click with the taser or a hit on a
  player with the baton, and not for mining or hitting a mob with one in hand. A player is told one
  refusal in two seconds, whichever tool or reason it was, not one per click event.
- **One clue search per case.** The search screen leaves out Start Search while somebody searches the
  case and says who (`search-running-status` in `clue-search-init-menu.yml`). A second detective
  could start a second search, and each clue went to whichever was asked first. The last clue's line
  now comes before the line that ends the search.
- **Only the searching detective can brush a clue out**, and is paid for it when it comes out of the
  ground, not when the brushing starts. Letting go halfway used to pay the full share. Anybody else's
  brushing is refused and nothing drops; the item that drops is the searcher's alone to pick up; and
  a clue's block cannot be broken. `ClueBrushEvent` now fires once, when the clue is out.
- A search that runs out of time or is called off takes back this case's clues lying on the ground
  as well as those the detective carries. How far past the scene's box it looks is the new
  `clue-sweep-margin-blocks` in `murder-clue-capture-minigame.yml`, 8 blocks as shipped.
- **A search started again does not bury a clue its detective already brushed out and kept.** It
  counts as found and pays nothing more, and only the other clues are placed. Every clue is a real
  item, and a restart used to hand out a fresh one for each. A clue carried over from an earlier
  claim is paid to the new one, so the clues still add up to the configured total. A clue whose
  item a cancel, a timeout or a forced loss took back, or whose item burnt, despawned or fell out of
  the world, is no longer counted, and its pay is taken back with it, so it is buried again. It is
  taken back from the detective the item came out for. Nothing is taken back once the case's search
  was won, and an item lost while a search of the case runs is taken back only if that search is
  lost or called off. A search is not started while a clue its detective already brushed out, and
  has not analysed, is not in their inventory or ender chest (a shulker box or a bundle there
  counts), and says which with the new `clues-not-carried-status` in `clue-search-init-menu.yml`.
  The new `/hs admin investigation unbrush <case> <player>` clears what a detective brushed out of a
  case, for a clue item lost in a way the server does not report. The copies
  `/hs admin investigation clues` gives staff now name the staff member, as every clue item names
  somebody, so one that burns takes nothing from a detective.
  A search that finds every clue already kept says so, with the new `all-found-line`, and ends won.
  The points for the corpse and the clues kept come in one progress message. The searcher clicking
  the body again is told it is their own search (`own-search-running-status`).
- **`message-paused-by-staff` and `message-resumed` now work.** Pausing or resuming a search with
  `/hs admin minigame` tells the detective; blank a line to send nothing. `message-paused-by-staff`
  replaces `message-paused`, whose text told the detective to return to the scene. While a search
  is paused no clue can be brushed out, and it cannot be won until it is resumed.
- **NPCs are no longer registered from a constructor.** `EntityNPCImp` and `MannequinNPCImp` are made
  through `create` and `registered`, and `PacketNPCImp` is abstract. An NPC that is removed now also
  leaves the manager's entity-id lookup, which kept the stale entry before. Nothing changes in game.

## For plugins that compile against the api

The api is now a module of its own, published as `com.minecraftcitiesnetwork:homelandsecurity-api`. README's
"Using the API" says how to depend on it. Its classes are inside the plugin jar, so declare it
`compileOnly`. The POM lists paper-api, WorldGuard, packetevents and `org.jetbrains:annotations`.

- **`ClueBrushEvent` fires once, when the clue is out of the ground**, a tick after the block turns,
  and only if the search still runs. It used to fire at the first stroke of the brush.
  `ObjectMinigame.onEntityComplete` on the clue search now does what a brushed clue does.
- **`InvestigationProgressManager.takeBackClues(investigationId, playerId, clueIds, pointsEach, reason)`
  is new.** It forgets that a detective brushed these clues, in every session they have on the case,
  takes `pointsEach` off their open session for each one that session had brushed, and says how many
  that was. It creates no session, and writes each session it changed once, only while its stored
  row is still there. The clue search calls it with the clues a cancel, a timeout or a lost search
  takes back, and for a clue item destroyed in the world.
- **`InvestigationProgressManager.addClues(investigationId, playerId, clueIds, pointsEach, reason)` is
  new.** It counts these clues as brushed in the detective's open session, creating it when there is
  none, pays `pointsEach` for each one not counted yet, saves it all in one write, and answers with
  the session's points.
- **`InvestigationProgressManager.addScannedClue` takes the points a scan pays and their reason**:
  `addScannedClue(investigationId, playerId, clueId, points, reason)`. It records a scan and pays
  `points` for the first scan of that clue in the session, saving both in one write, and answers with
  the session's points, or empty when the clue was scanned already and nothing was paid. Pass 0 to
  record the scan alone. The three-argument `addScannedClue(investigationId, playerId, clueId)`, which
  answered a `Boolean`, is removed.
- **Every save of a progress session after the first writes only while its row is stored**, a
  closing one and `saveSession(sessionId)` included, and its award row goes in the same write. A
  save that pays nothing writes no award row.

### New coordinates

- **The package is `com.minecraftcitiesnetwork.homelandsecurity`**, all lower case, where it was
  `net.democracycraft.homelandSecurity`. The api is under `com.minecraftcitiesnetwork.homelandsecurity.api`.
- **The api's packages are named by feature**, where they were named by layer (`data`, `gameplay`,
  `service`). A class keeps its name; its import changes. Under `...homelandsecurity.`, old to new:
  - `api.data.damage` to `api.investigation.fight`
  - `api.data.investigation`, `api.gameplay.investigation`, `api.gameplay.crime`,
    `api.gameplay.death.cause` and `api.gameplay.engine.events.investigation` to `api.investigation`
  - `api.data.investigation.clues`, `api.gameplay.investigation.clues` and
    `api.gameplay.engine.events.clue` to `api.investigation.clue`
  - `api.data.investigation.clues.corpse`, `api.gameplay.corpse` and
    `api.gameplay.engine.events.corpse` to `api.investigation.clue.corpse`
  - `api.gameplay.investigation.clues.brushable` to `api.investigation.clue.brushable`
  - `api.data.driven` and `api.driven` to `api.investigation.clue.driven`
  - `api.gameplay.investigation.progress`, `api.gameplay.engine.events.progress` and
    `api.service.dto`'s `ClueDiscoveryType` and `InvestigationProgressSessionDto` to
    `api.investigation.progress`; its `EmergencyReportDto` to `api.emergency`
  - `api.gameplay.investigation.step` and `api.gameplay.engine.events.step` to `api.investigation.step`
  - `api.data.record` and `api.gameplay.record` to `api.record`
  - `api.gameplay.jail` and `api.gameplay.engine.events.jail` to `api.jail`
  - `api.gameplay.minigame`, `.region`, `.scene`, `.replay` (with `.actor`, `.camera`,
    `.timeline`) and `.tool` (with `.item`, `.scanner`) to `api.minigame`, `api.region`,
    `api.scene`, `api.replay` and `api.tool`, the same sub-packages under them
  - `api.gameplay.engine.events.tool` to `api.tool`; `api.gameplay.engine.events.npc` and
    `api.util.npc` to `api.npc`
  - `api.gameplay.roles` (with `.perpetrator`, `.police`, `.victim`) to `api.role`
  - `api.gameplay.engine.events`, `api.gameplay.engine.activable` and `api.util.event` to `api.util`
  - `api.util.marker`, `api.util.pathfinding` and `api.util.permission` to `api.marker`,
    `api.pathfinding` and `api.permission`
  - `api.gameplay.service`'s `HomelandSecurityGameplayService` to `api`
  - `api.service` and `api.gameplay.engine.management`, split by feature: each service and manager
    is in the package of what it serves, such as `api.notification`, `api.economy`, `api.guide`,
    `api.emergency`, `api.profile`, `api.nexo`, `api.investigation.fight` and `api.replay`
  - `api.util`'s `PlayerNames` to `api.profile`, and its `CaseReference` and `InvestigationTitles`
    to `api.investigation`.
    `api.data` and the rest of `api.util` are as they were.
- **The Maven group is `com.minecraftcitiesnetwork`**, where it was `net.democracycraft`. The artifact is
  still `homelandsecurity-api`.
- The plugin class is `com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity`. The plugin's
  name, `HomelandSecurity`, its jar, permissions, commands, config files and tables are as they were.

### Finding the api

- **`HomelandSecurityApi` is a service.** Load it with
  `Bukkit.getServicesManager().load(HomelandSecurityApi.class)`. The static
  `HomelandSecurityApi.getInstance()` is gone.
- **It is registered once the plugin has finished starting**, after its configs, its database and
  every manager it hands out exist. That is some ticks after the server starts ticking. It is absent
  before that, absent if the start failed, and unregistered on disable. Look it up where you use it,
  or listen for Bukkit's `ServiceRegisterEvent`. Every getter is safe once the service is there.
- `HomelandSecurityApi` no longer hands out config objects, the clue collector, the driven clue
  manager or the scanner locations. It lists managers and services by their interfaces.

### What changed shape

- **`PlayerTrackingManager.startTracking` returns a `StartResult`**. It was `void`. `STARTED` is a
  session begun. `SELF`, `SWITCHED_OFF` and `OFFLINE` change nothing: the officer is the target,
  tracking is switched off in `player-tracking-config.yml`, or the target is not online.
  `canStart(officer, target)` answers the same without starting anything.
- **`PlayerTrackingManager.isDrawing(officer)` is new.** A target who logs out holds a
  track rather than ending it, so `isTracking` stays true. This says whether the track is drawing
  on the action bar, and is false while it is held. An implementation of the interface outside this plugin must add it.
- **`ToolRegistry` answers at once, on the main thread.** Its methods returned futures. They now
  return the answer: `isPlayerUnderEffect` and `isPlayerUnderCooldown` a `boolean`,
  `getPlayersUnderEffect` a `Collection<UUID>`, `getRemainingEffectTime` and
  `getRemainingCooldownTime` an `OptionalLong` where each was a future of an `Optional<Long>`, and
  `putEffect`, `removeEffect`, `putCooldown` and `removeCooldown` nothing. A failure is thrown to the caller.
  Its maps are no longer concurrent, and a call from any other thread throws `IllegalStateException`.
- **`CrimeScene` has `world()`.** An `Optional<World>`: the scene's world, empty once it has
  unloaded and nothing holds it any more. It never throws and asks the server nothing, so it can be read off the main thread. A
  plugin that implements `CrimeScene` itself must add it.
- **Accessors have no `get`.** `getInvestigationManager()` is `investigationManager()`,
  `fight.getAttacks()` is `fight.attacks()`, and so on, across the api. A method an outside type
  declares (`getHandlers()`), a lookup that takes an argument (`getActiveSentence(id)`) and a boolean
  (`isX()`) keep their names.
- **What may be absent is an `Optional`, never a null.** No published method returns null or takes a
  null. Among them: `ProfileService.getName`, `getUUID` and `getSkin` complete with an `Optional`;
  `AttackType.valueOfIgnoreCase` and `Hazard.ofDamageType` return `Optional`; `Skins.of`,
  `PlayerNames.knownName`, `PlayerCorpseDto.skin` and `AttackDto.answeringAttacker` return
  `Optional`; `InvestigationCreateEvent.creator()` and `PlayerToolEffectRemovedEvent.removerPlayer()`
  return `Optional<Player>`; `LethalAttacks.lastLethalOn` returns `Optional<AttackDto>` and
  `lastLethalIndexOn` returns `OptionalInt`, where it returned `-1`.
- **`StepInNotice` has a fifth component, `lives`**, an `Optional<StepInNotice.Lives>`: which life of
  the attacker, the victim and the bystander the notice was told in. The four-argument constructor is
  kept, so code that builds a notice still compiles. A record pattern with four components no longer
  compiles: add the fifth, or read the accessors.
- **`AttackDto.attackerLife()` and `AttackDto.victimSideLife()`** are `OptionalInt`s: which life of
  whoever answers for a hit its harm was begun in, and which life of whoever's side it is on it lands
  on, each numbered by how many times that player had died since the server started. Empty for a hit
  stored before 2.0.0. Both are default methods, returning empty, so an implementation from outside
  the plugin still compiles.
- **Every signature says `@NotNull`**, from `org.jetbrains.annotations`. A reason or a metadata text
  that was nullable, as in `JailingManager` and `CriminalRecord`, is a `@NotNull String`.
- **`JailingManager.getActiveSentence` returns `Optional<SentenceSnapshot>`**, where it returned the
  database row. `SentenceSnapshot` is a new interface. Its texts are `Optional<String>`, its times
  `OptionalLong`, and `serving()` is a `boolean`.
- **`JailResult` is a sealed interface**: `Jailed` with its region, or one `Refused` record per
  reason. It was a record with a `success` flag and a nullable region. Callers `switch` over it.
- **`CriminalRecord.recordWantedLevelChange` takes one `WantedLevelChange`**, built with
  `WantedLevelChange.of(actor, amount)` and only what the caller has. The five overloads are gone.
- **`PlayerNames.displayActor` shows a stored actor by name**: an account's UUID as its name now,
  `player:<name>` as the name, and the console and the plugin's own actors as `config.yml` calls
  them. `PlayerNames.configureActors` is new and sets those two names. `PLAYER_ACTOR_PREFIX`,
  `ADMIN_ACTOR_PREFIX`, `SYSTEM_ACTOR_PREFIX` and `CONSOLE_ACTOR` are new constants beside it, the
  spellings the plugin writes and reads.
- **`EconomyService.format(double)` is new.** It writes an amount the way the economy writes money.
  A class that implements `EconomyService` must add it.
- **`LethalAttacks.lifeEndingInDeath(attacks, victim)` is new.** It gives the hits of the life a death
  ended: everything after the victim's earlier death in the same fight, the killing blow included.
- **`PacketBrushableAdapter.of(...)` is gone from the api**, and the adapter no longer takes a config.
  `PacketBrushableAdapter.refresh(player)` and `BrushableAdapter.apply(players...)` no longer take the
  plugin.
- **`InvestigationAccessHelper` is no longer in the api.** It moved to the plugin's
  `investigation.progress` package, and its constructor takes a `Plugin` and four suppliers.
- `DetectiveStepChangedEvent`'s `previousStep()` and `currentStep()` are `Optional`s, and it is built
  with `DetectiveStepChangedEvent.started`, `.finished` or the constructor that takes both steps.
- **Nothing in the api is named `Imp`.** The value types the api hands out are published, and each
  is named for what it is:
  - Nine plain values are now one record each, with the interface's name. The interface is gone,
    and its factories (`of`, `now`, `createJail`, `builder`...), default methods and nested types
    (`JailHistoryDto.JailHistoryType`, `WantedLevelHistoryEntryDto.Builder`) are on the record under
    the same names. Each record's constructor is now a published constructor. A class that
    implemented one of these interfaces cannot any more.

    | Was | Is |
    |---|---|
    | `TimestampDto` and `TimestampDtoImp` | record `TimestampDto` |
    | `TimeDto` and `TimeDtoImp` | record `TimeDto` |
    | `DateDto` and `DateDtoImp` | record `DateDto` |
    | `LocationDto` and `LocationDtoImp` | record `LocationDto` |
    | `BlockPositionDto` and `BlockPositionDtoImp` | record `BlockPositionDto` |
    | `DescribableDto` and `DescribableDtoImp` | record `DescribableDto` |
    | `KeyedDescribableDto` and `KeyedDescribableDtoImp` | record `KeyedDescribableDto` |
    | `JailHistoryDto` and `JailHistoryDtoImp` | record `JailHistoryDto` |
    | `WantedLevelHistoryEntryDto` and `WantedLevelHistoryEntryDtoImp` | record `WantedLevelHistoryEntryDto` |

    `JailHistoryDtoImp.createJailEntry`, `createRecaptureEntry` and `createReleaseEntry` are gone:
    they were the same as `JailHistoryDto.createJail`, `createRecapture` and `createRelease`.
  - The attack, clue and corpse classes keep their interfaces and are renamed. So are the two
    describables, whose interfaces have other implementations.

    | Was | Is |
    |---|---|
    | `AttackDtoImp` | `RecordedAttack` |
    | `EntityAttackDtoImp` | `RecordedEntityAttack` |
    | `AttackerAttackDtoImp` | `RecordedAttackerAttack` |
    | `WeaponAttackDtoImp` | `RecordedWeaponAttack` |
    | `ProjectileAttackDtoImp` | `RecordedProjectileAttack` |
    | `HazardAttackDtoImp` | `RecordedHazardAttack` |
    | `AnonymousAttackDtoImp` | `RecordedAnonymousAttack` |
    | `AnonymousProjectileAttackDtoImp` | `RecordedAnonymousProjectileAttack` |
    | `ClueDtoImp` | `RecordedClue` |
    | `OwnedClueDtoImp` | `RecordedOwnedClue` |
    | `CorpseDtoImp` | `RecordedCorpse` |
    | `EntityCorpseDtoImp` | `RecordedEntityCorpse` |
    | `TameableCorpseDtoImp` | `RecordedTameableCorpse` |
    | `PlayerCorpseDtoImp` | `RecordedPlayerCorpse` |
    | `DescribableImp` | `SimpleDescribable` |
    | `KeyedDescribableImp` | `SimpleKeyedDescribable` |
- Removed: `DynamicListener`, and the factories nobody called.

## For contributors

- The build is three Gradle modules: `api`, `core` and `platform/paper-plugin`. The plugin jar is in
  `platform/paper-plugin/build/libs/`.
- The database tests run on MariaDB 10.11, the version production runs, through Testcontainers.
  They fail when Docker is not running, so `./gradlew build` needs Docker.
- `./gradlew plugwrightTest` runs the live-server tests: bots join a real Paper 26.3 server and check
  every command's tab completions and what each command does against snapshots. It needs Docker and
  Node, and no CI job runs it. `TESTING.md` covers it.
- Every version is in `gradle/libs.versions.toml`. `CLAUDE.md` says how a release is cut.
- HomelandSecurity is released under the MIT licence.
