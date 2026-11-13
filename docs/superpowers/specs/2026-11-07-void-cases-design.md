# Void cases and charges instead of deleting them

## Goal

DHS asks admins to delete cases and wanted points they believe are wrong. A delete leaves no trace,
and deleting a case also removes every fight and attack row under it - the only evidence of
whether a bug made the case. Give DHS a **void** instead, at two sizes:

- **Void a case** - everything the case put on anybody's record.
- **Void a charge** - one wanted entry on one player's record, whether it came from a case or was
  filed by hand. A wrong wanted point often comes from a case that is otherwise right: the
  bystanders bug named the killer correctly and the people nearby wrongly, and voiding that case
  would clear the killer too.

Either way the player gets exactly what a delete gives them, straight away, and the owner can
review the void in game and either uphold it or reinstate it.

Admin delete stays as it is, for the owner alone. **Void Charge replaces the Remove Charge
button**, so every removal DHS makes lands in the review list.

## What a void does

1. **To the player: the same as a delete, at once.** It goes through `CaseRecordEraser`, unchanged:
   `erase` for a case, `eraseCharge` for a charge - the rules `/hs admin investigation delete` and
   `/hs admin wanted delete` already go by, and already tested. What comes off depends on where
   each charge stands:
   - **Outstanding** (not yet jailed for): its wanted points come off the level and its unpaid fine
     is cancelled.
   - **Served**: a jailing that answered only for voided charges is erased with its release,
     recaptures and escape, and a player still serving it is released. A jailing that also answered
     for other charges stays, with the voided charges' minutes and reasons taken out. A fine already
     collected is refunded by the government that received it.
2. **To the case** (a case void only): it leaves gameplay. The scene, corpse, clue minigame and
   emergency reports are torn down as a delete tears them down, and the case is unloaded from
   `InvestigationManagerImp`. Its rows - base, murder subtype, fights, attacks, clues, detectives,
   progress - are not touched. A charge void leaves its case alone: the other suspects' charges
   still stand.
3. **On record: a void row.** Who voided it, when, why, and a snapshot of every charge the eraser
   took off (who it was on, wanted points, minutes, fine, reason, original filing time and id), plus
   the counts the preview reported: jailings erased, players released, fines cancelled or refunded.
   The eraser removes those charges from the criminal record, so without the snapshot the reviewer
   could not see what was taken.

A charge with nothing left to take off - one already removed by the old Remove Charge button, or
settled by `/hs admin wanted clear` - cannot be voided; its button is left out.

## Review

The owner reviews voids in game, through the same screens DHS used to decide.

- **Why in game, not from the tables.** The stored rows are not what the plugin decided.
  Self-defence is recomputed on load and the `self_defence` column is only a cache; attacks come
  back in engine order and `MurderInvestigationDtoBuilder.buildFight` re-sorts them before any rule
  reads them. Reading the tables, a reviewer checks a cache against unsorted hits, and a bug in
  either step is invisible. It would also make the review need database access.
- **List.** The Voided list holds case voids and charge voids together, newest first: kind, case
  reference (or "filed by hand"), the players whose wanted points came off, voided by, when, and
  how many charges came off. Each row opens that void's detail dialog. It names players rather than
  the victim because a voided case is not loaded and no void row holds the victim. The players come
  from the void registry, which reads them off the snapshot charges at boot, so opening the list
  reads nothing from the database.
- **Open.** The detail dialog's Open Case button opens the case the void came from.
  - For a **case void**, it loads that one case through the same modules and builder the boot
    uses. The case is **not** registered with the investigation manager, so nothing in gameplay
    finds it and it never saves. Replay and audit work as on any case.
  - For a **charge void**, the case is still live, and the button opens it as it is.
  - Either way, actions that change a case (claim, close, drop, charge, void) are left out of the
    screen while it is opened for review, per the dialog rule for actions that do not apply.
  - A charge filed by hand has no case, so the button is left out.
- **Uphold.** Nothing to do: the void stands. For a case void, the owner may hard-delete the case
  later, from the detail dialog or with the existing `/hs admin investigation delete`, which must
  accept a voided case. Its void rows cascade with it, and the eraser finds no charges left for the
  case and changes nothing.
- **Reinstate.** The detail dialog's Reinstate button deletes the void row and re-files each
  snapshotted charge as a new charge on today's date, with its original wanted points, minutes,
  fine, reason and case id (see "Order of a void, and failure" for why the row goes first). For a case void it also loads the case back into the manager. A case whose
  status needs a live scene (`OPEN`, `REPORTED`, `NOT_REPORTED`) comes back as `COLD`, because its
  scene, corpse and minigame were torn down and are not rebuilt.
- **Webhooks.** Two new events, so a channel takes only what it lists:
  - `case-voided`: case reference, who voided it, reason, charges removed. It names no suspect.
  - `charge-voided`: the player, wanted points, case reference if any, who voided it, reason. It
    names the player charged, so it is its own event, under the same rule that keeps
    `case-suspects-named` apart.

## Permissions

| Node | Grants | Default |
| --- | --- | --- |
| `homelandsecurity.void` | the Void Case and Void Charge buttons | op |
| `homelandsecurity.void.review` | the Voided list: open, reinstate, clear records | op |

Review has its own node, not `admin.tools`, so the owner can share review with somebody trusted
without handing them jailing and release. DHS is given `homelandsecurity.void` and nothing that
deletes. The detail dialog's Delete button also needs `admin.tools`, the node delete has today, so
a reviewer who is not an admin can reinstate but not purge.

## Replacing Remove Charge

- The Remove Charge button, `WantedChargeRemoveMenu`, its settings record and config class, its
  `registerConfigs()` entry and `game-config/menu-config/record/wanted-charge-remove-menu.yml` are
  removed. Void Charge takes the button's place on the wanted entry screen.
- `homelandsecurity.wanted.remove` is removed from `paper-plugin.yml` and
  `HomelandSecurityPermission`. Nothing checks it any more; a server that granted it keeps a
  harmless dead grant.
- `CriminalRecord.removeCharge` stays. It is in `api/`, which other plugins compile against, and
  removing it is a breaking change for no gain here.
- Removal rows already in `wanted_level_history` keep reading and showing in the wanted history as
  they do now. `removes_change_uuid` stays.
- An operator's copy of the removed menu file stays on disk, unread. `BundledYaml` copies only
  files that are registered, so it never returns on a fresh server.

## Dialogs

Everything is a dialog. The one command is an opener, as `/hs search` is for the admin search.

**Voiding a case, from the case screen.**

- `MurderInvestigationMenu` gains a **Void Case** button. It is left out (`null`) unless the
  viewer has `homelandsecurity.void` and the case is loaded, not voided, and not opened for review.
  Nothing about it is earned, so it is never shown locked.
- Clicking it works out the preview off the main thread, then opens **`VoidCaseConfirmMenu`**,
  shaped like the removed `WantedChargeRemoveMenu`:
  - **Body.** The case reference and victim, then what the void takes off - the same facts the
    delete preview prints: wanted points across how many players, jailings, players released at
    once, fines cancelled or refunded, and each kept jailing with the minutes coming off it. A case
    that touched no record says so.
  - **Input.** A required reason, length-capped from config.
  - **Buttons.** Void Case and Cancel.

**Voiding a charge, from the wanted entry screen.** Reached by `/hs record criminal <player>`,
View Wanted History, then a charge; or from the audit views (`CustomChargeMenus`).

- `WantedEntryMenu` gains a **Void Charge** button where Remove Charge was. It is left out unless
  the viewer has `homelandsecurity.void` and `CaseRecordEraser.previewCharge` finds something to
  take off - so it shows on outstanding and served charges alike.
- Clicking it opens **`VoidChargeConfirmMenu`**: the player, the charge's reason, wanted points,
  time, fine and filed date, and the case reference, or the wanted entry screen's none-text for a
  charge filed by hand; then what comes off - whether the points leave the current level, the
  jailing erased or the minutes cut from a shared one, whether the player is released, the fine
  cancelled or refunded. A required reason; Void Charge and Cancel.

**Confirming either.** The handler re-checks the permission, that the target still exists and is
not voided, that there is still something to take off, and that the reason is not blank. A blank
reason reopens the dialog with a line saying a reason is needed, because a refusal in chat would sit
under the dialog unseen. Otherwise it closes the dialog, then runs the void; the result and any
failure go to chat, which is visible once the dialog is gone.

**Reviewing.**

- **Opening.** `/hs voided` opens the list. `AdminSearchMenu` also gains a **Voided** button for
  viewers with `homelandsecurity.void.review`, left out for anybody else.
- **`VoidedListMenu`** - the list, paginated like `AdminSearchResultMenu`. One button per void:
  kind, case reference or "filed by hand", and date as the label; the players, voided by, reason
  and charge count in the tooltip. A void whose records were not cleared is marked in its
  label. An empty list says so in the body.
- **`VoidDetailMenu`** - one void.
  - **Body.** Kind, case reference, the players, voided by, when, the reason, and what
    came off: each snapshot charge (player, wanted points, time, fine, reason, filed date), then
    jailings erased, players released and fines.
  - **Buttons.** Open Case, left out for a charge filed by hand. Reinstate, which opens a
    confirmation. Clear Records, shown only when `records_erased` is false, which runs the eraser
    again. Delete, for case voids only and only with `admin.tools`, which opens a confirmation. Back,
    to the list where it was left.
- **`ReinstateVoidConfirmMenu`** and **`DeleteVoidedCaseConfirmMenu`** say what the action does
  and ask once. Reinstate lists the charges being re-filed and, for a case, that it comes back cold
  if its status needs a scene. Delete says it cannot be undone.
- Every handler re-checks its permission and that the void still exists: two reviewers can act on
  the same void, and a reinstated or deleted void's dialog can still be on somebody else's screen.
  A stale click closes the dialog and says in chat why, with the refusal the voider would give.
- Opened for review, the case screen leaves out everything that changes the case. It asks one
  question, `mayChange`: false for review, and false for a screen still open on a copy of the case
  the manager no longer holds, such as a detective's screen left open while DHS voided the case.
  Close, drop, void, and the steps screen's track and refresh all ask it, at build and on click.

Each menu has its own file under `game-config/menu-config/` (titles, labels, tooltips, widths, page
size, body templates), a settings record, and a `registerConfigs()` entry, as every menu does.

## Order of a void, and failure

On confirm, on the main thread unless noted:

1. Re-check as above.
2. Build the preview (`CaseRecordEraser.preview` or `previewCharge`) and from it the snapshot.
3. Write the void row and its snapshot charges in one `transaction` (database executor), with
   `records_erased` false.
4. For a case void, unload and tear down the case.
5. Run `CaseRecordEraser.erase` or `eraseCharge`.
6. Set `records_erased` true; fire `CaseVoidedEvent` or `ChargeVoidedEvent` through an
   `EventPublisher`; tell the sender.

The void row is written first because it is the only record of what is about to be taken. If step 3
fails, nothing has changed: tell the sender and stop. If step 5 fails, the void stands but the
player's record still carries the charges: the row keeps `records_erased` false, the list marks it
"records not cleared", and the detail dialog's Clear Records button runs the eraser again. That
retry is safe because the eraser changes nothing on a second run (`CaseRecordErasureTest`). A mark
that fails after a good erase is treated the same way: the row says not cleared, so it is.

The event fires once per void, even when the erase fails: the void stands either way. Clear Records
announces nothing.

One voider action runs at a time, whatever it is on: void, clear records, reinstate or delete. A
second one while the first is running is refused (`IN_PROGRESS`), checked on the main thread. Voids
are rare, and two on different targets can still touch the same records.

A charge with nothing to take off cannot be voided. A case that touched no record can: its void
still takes the case out of play and keeps it for review.

**Reinstate and Delete wait for the records to be cleared.** While `records_erased` is false, the
charges may still be on the record, so reinstating would file them twice, and deleting would
leave them pointing at a case that is gone. Clear Records comes first.

**Reinstate deletes the void row before it re-files.** It first loads everything that can fail -
the snapshot, every record, and for a case the case itself - then deletes the row, and re-files only
if that delete removed it. The row count decides, so two reviewers reinstating at once cannot file
the same charges twice. The actor on a re-filed charge is the reviewer's UUID, and its metadata is
`reinstated:<void id>`. A case reinstated as `COLD` is saved after it is registered, since nothing
saves a case before then.

## Data

Two new tables in `src/main/resources/schema/tables.sql`. **No migration**: `CREATE TABLE IF NOT
EXISTS` creates a new table on existing servers, and a migration could not create these anyway,
since migrations run before `investigations` exists on a fresh database.

```sql
CREATE TABLE IF NOT EXISTS `record_voids` (
  `void_uuid` VARCHAR(36) NOT NULL,
  `void_kind` VARCHAR(16) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36),
  `voided_at_epoch_ms` BIGINT NOT NULL,
  `voided_by_unique_identifier` VARCHAR(36) NOT NULL,
  `reason` TEXT NOT NULL,
  `records_erased` BOOLEAN NOT NULL,
  `jailings_erased` INT NOT NULL,
  `players_released` INT NOT NULL,
  `fine_cents_cancelled` BIGINT NOT NULL,
  PRIMARY KEY (`void_uuid`),
  KEY `idx_record_voids_investigation_unique_identifier` (`investigation_unique_identifier`),
  CONSTRAINT `fk_record_voids_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `record_void_charges` (
  `change_uuid` VARCHAR(36) NOT NULL,
  `void_uuid` VARCHAR(36) NOT NULL,
  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36),
  `changed_at_epoch_ms` BIGINT NOT NULL,
  `wanted_points` INT NOT NULL,
  `sentence_minutes` INT,
  `fine_cents` BIGINT,
  `reason` TEXT,
  PRIMARY KEY (`change_uuid`),
  KEY `idx_record_void_charges_void_uuid` (`void_uuid`),
  CONSTRAINT `fk_record_void_charges_void_uuid` FOREIGN KEY (`void_uuid`) REFERENCES `record_voids` (`void_uuid`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

- `void_kind` is `CASE` or `CHARGE`. A case void always has its case id; a charge void has one when
  the charge came from a case.
- `change_uuid` is the erased charge's own id, so a charge can be in only one void.
- A charge void's case id cascades too: hard-deleting a case erases everything it left on records,
  so a void of one of its charges has nothing left to stand for.
- `sentence_minutes` stays nullable: a charge filed before charges had time has none and is priced
  at the jail dialog's rate, and reinstating must re-file it the same way rather than invent a time.

**Boot load.** Each murder-case mapper has one select, taking a `CaseScope`, whose `WHERE` is
`LiveCases.IN_SCOPE`. The boot's scope, `CaseScope.live()`, adds `NOT EXISTS (SELECT 1 FROM
record_voids v WHERE v.void_kind = 'CASE' AND v.investigation_unique_identifier = ...)` to every
module's query, so voided cases cost the boot nothing. Filtering only the base query would still
fetch every voided case's attacks and drop them. `BootLoadQueryCountIT` must still pass.

**One-case load.** `CaseScope.one(id)` runs the same selects for one case, voided or not, used only
by review and reinstate. That is one query per module for one case, which is not the per-case boot
pattern the boot rule forbids.

**Voided list.** `record_voids` is small and is loaded whole at boot into an internal `RecordVoids`
registry, which backs the list dialog and the "already voided" check. Each void in it carries the
players its charges were on, read with the charge holders at boot, so the list needs no query. The
snapshot charges themselves are read when a void's detail dialog opens, not at boot.

**Readiness.** The voider is built after the voids are loaded and the eraser, the jail and the
database are up, so `findRecordVoider()` is the one check that voiding is ready. The Void Case and
Void Charge buttons and the Voided list ask it, and hand the voider to the screens they open; those
screens read through the voider and do not check again. Until then the list says it is still
loading.

## Types and files

New, under `internal/gameplay/record/voiding/` unless noted:

- `RecordVoid` (record): the void row; `VoidKind` (enum); `VoidedCharge` (record): one snapshot
  charge.
- `RecordVoider` - builds the snapshot from a `CaseRecordEraser.Preview` (pure, rule-tested), runs
  a void in the order above, and reinstates.
- `RecordVoids` - the in-memory registry of voids.
- `CaseVoidedEvent`, `ChargeVoidedEvent` under `internal/gameplay/event/`.
- `RecordVoidMapper` and row records under `internal/util/database/`.
- `VoidCaseConfirmMenu` under `ui/dialog/game/investigation/`; `VoidChargeConfirmMenu` under
  `ui/dialog/game/record/`; `VoidedListMenu`, `VoidDetailMenu`, `ReinstateVoidConfirmMenu`,
  `DeleteVoidedCaseConfirmMenu` under `ui/dialog/game/audit/`; a settings record and config class
  for each, and a yml for each under `game-config/menu-config/`.
- `VoidedCommand` under `internal/command/` - `/hs voided`, the opener.

Changed:

- `InvestigationManagerImp` - an internal `unloadInvestigation` that removes a case from memory
  and indexes **without** the deletion tombstone. `removeInvestigation` tombstones, which would
  block every save after a reinstate. Not added to the `api` interface.
- `InvestigationAdminCommand.deleteInvestigation` moves into a service. Its teardown (minigame,
  scene, corpse, emergency reports) is one method that both delete and void call, so the two
  cannot drift. Its row delete is another, so the Delete dialog and the command run the same code.
  There is one `CaseRecordEraser`, `findCaseRecordEraser()`, which delete and void both use.
- Every murder-case load module and mapper: one select scoped by `CaseScope`, which is both the
  boot filter and the one-case load.
- `MurderInvestigationMenu`: the Void Case button, and `mayChange`, which every case-changing button
  and handler asks, here and on the steps screen.
- `WantedEntryMenu`: Void Charge in place of Remove Charge.
- `AdminSearchMenu`: the Voided button.
- Removed: `WantedChargeRemoveMenu` and its config pieces, and `wanted.remove` (see Replacing
  Remove Charge).
- `WebhookEvent` gains `CASE_VOIDED("case-voided")` and `CHARGE_VOIDED("charge-voided")`;
  `DiscordWebhookListener` handles both.
- `HomelandSecurityPermission` and `paper-plugin.yml`: the two new nodes.
- Why a void or a review action was refused or failed is one table of lines in `messages.yml`,
  under `voided.`, sent through `VoidReplies` by every void screen. A menu's own yml keeps only what
  is its own, such as what a finished action took off.
- `discord-webhooks-config.yml`: a template entry (title, body, colour) for each new event under
  `events:`, its comment naming the placeholders, and `charge-voided`'s marked as naming the player.
- `CLAUDE.md`: a section on voiding beside the erasure and fines notes.

## Conventions

- **Database**: new tables in `tables.sql`, schema snapshot updated, no migration (see Data);
  the void write is one `transaction`; rows are records filled by name.
- **Dialogs**: buttons only through `MenuDialogs.button` / `closeButton`; an action that does not
  apply is left out, never a button that reports failure into chat; every handler re-checks.
- **Menu config**: one yml, settings record and `registerConfigs()` entry per menu; every key
  commented; labels and templates in config, not Java.
- **Commands**: the `/hs voided` opener, a Cloud bean added to `registerCommands()`.
- **Permissions**: declared in `paper-plugin.yml` and checked, so `ConventionTest` holds.
- **Localisation**: every line through `Messages`; names through `PlayerNames`, cases through
  `CaseReference`; no raw UUIDs. The reason is player-typed and bound unparsed.
- **Configuration**: the webhook event templates documented in their shipped comments.
- **Threading**: database work on `HomelandDatabase`'s executor, back with `runTask`; the eraser
  already completes on the main thread.
- **Currency**: no new money code; refunds and cancellations are the eraser's.
- **Discord**: player-typed reason through `DiscordMarkdown.escape`.

## Testing

- **Rule tests**: the snapshot holds exactly the charges the preview erases, with every field
  carried over (distinct values in every field, timestamps far from zero and now), for a case and
  for one charge; a charge void of an outstanding charge and of a served one each take off what
  `eraseCharge` takes off; reinstate re-files each charge with its points, minutes (including
  none), fine and reason; a scene-needing status comes back `COLD`; a second erase of a voided case
  or charge changes nothing; a charge with nothing to take off offers no Void Charge.
- **Database tests** (Testcontainers): void and snapshot rows round-trip, for both kinds; the boot
  load leaves out a case-voided case and its fights and attacks, and keeps a case with only a
  charge voided; a one-case load builds the same DTO the boot load builds for that case; hard
  delete of a voided case cascades its void rows and its charge voids; `BootLoadQueryCountIT` still
  passes; `SchemaSnapshotTest` matches.
- **Wiring tests**: `ConventionTest` (new nodes, removed node, listener), `ShippedConfigTest` (the
  six new menu files, the removed one gone, messages, webhook comment), `DialogWiringTest` (the six
  new menus and the three changed).
- **Live server** (`./gradlew runServer`):
  - Void an open case with a jailed suspect from its case screen: check the confirmation's
    preview, that a blank reason is refused in the dialog, that the scene and corpse are gone and
    the suspect is released and refunded.
  - Void one suspect's outstanding charge, and another player's served charge, from the wanted
    entry screen: check the points leave the level, the served player is released if still in
    jail, and the case stays live for the other suspects.
  - From `/hs voided`: open the voided case and run its replay, check no case-changing button
    shows, reinstate it and one charge void, and check the wanted points are back and the case is
    `COLD`. Without `admin.tools`, check Delete is absent.

## Known limitations

- **Served time cannot be given back, and reinstating does not re-jail.** Reinstated charges are
  outstanding again and will be answered for at the next jailing.
- **Reinstated charges carry today's date**, not the original filing date. The original date
  stays in the snapshot until the void row is deleted on reinstate. This follows from re-filing
  rather than restoring.
- **Payouts and Discord posts already made stay made**, as with delete.
- **A case can only be voided from its case screen**, and a charge only from its wanted entry
  screen. Every loaded case is reachable through the admin search, and every charge through
  `/hs record criminal`.
- **A reinstated case does not get its scene back.** That is why it returns as `COLD`.
- **Removals made with the old Remove Charge button are not in the review list.** They were never
  voids. They stay in each player's wanted history, as before.
