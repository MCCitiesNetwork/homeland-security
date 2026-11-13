# Dialog overhaul

## Goal

Give all 47 dialogs one layout, make Back always return to the previous screen, keep results on
screen instead of in chat, add the screens players and staff are missing, and make long lists usable
at production size (12,942 murder cases).

The agreed design is shown in two artifacts:

- Prototype: https://claude.ai/artifact/N94UBbxq7kyERLNXSC3vKt
- Plan: https://claude.ai/artifact/MJjXL7MiUphWYZnKDQgiNJ

The audit those are based on found:

- seven button widths;
- a two-column grid with no fixed place for Back;
- 14 actions that close the screen and answer in chat;
- four Back or Cancel buttons that skip a screen;
- about a dozen screens that don't name their case or player;
- no home screen.

## Decisions

1. **One column for every dialog.** It is the only layout where no button is left alone on a row
   and no two widths share one.
2. **A bare `/hs` opens Home.** `/hs help` keeps the chat list.
3. **Staff use the player file.** For staff it replaces Criminal Record, Police Record and the case
   search. A player sees their own record through My Status.
4. **Other detectives' cases open read-only from the board** for anyone with
   `homelandsecurity.investigation.active.all`. Changing them still needs override.

## Layout rules

Every dialog follows these. Each is enforced by `MenuDialogs` or checked by a wiring test.

- **Exit slot.** Back, Cancel and Close are the dialog's `exitAction`, never a grid button. Back is
  labelled with its destination: `« Back to Suspects`. A root screen's exit is Close. A confirmation's
  exit is Cancel.
- **Title.** `AREA » Subject`, with the area in bold server blue. Every screen about a case or a
  player names it in the area: `CASE F524-367B » Suspects`, `PLAYER 00f3 » Debts`.
- **One column, one width.** `DialogType.multiAction(buttons).columns(1)`. Every button is the
  style's button width (300), and the body is the same width.
- **Button order.** Screens to open, then actions, then settings, then irreversible actions.
  Paging goes after list rows.
- **Colour by role.** Each button gets its colour from its role, never from its label:

  | Role | Colour |
  |---|---|
  | Opens a screen | #00AAFF |
  | Main action | #7BE3D2 |
  | Setting | #F4B862 |
  | Irreversible | #FF8080 |
  | Exit | #9AA4BA |
  | Paging | #66CCFF |

  Body text uses grey labels (#9AA4BA), off-white values (#EEF1F8), and soft gold (#FFD98C) for
  the key word. Button backgrounds stay the vanilla texture.
- **Results on screen.** After an action, the player lands on the screen they need next, with a
  status line at the top: green for success, red for an error. Only actions that put the player in
  the world close the dialog: crime scene, replay, escort, duel.
- **Confirmations look alike.** The body states what will happen, there is one action button, and
  Cancel is in the exit slot.
- **Forms.** An input has only a label. A short format hint goes in the label in grey. Anything
  longer is a plain sentence in the body. A missing or malformed value re-shows the form with what
  was typed and a red status line naming the field and the fix.
- **Typed amounts.** Fines are text boxes in whole dollars. Durations are one text box read by
  plugin-infrastructure's `DurationParserUtil` (`30m`, `2h`, `1d`); this replaces the separate
  amount and unit fields. Sliders are only for ranges of about 20 steps or fewer, such as replay
  speed.
- **Long lists.** A list opens on a useful slice and shows how many items match. It has a find box,
  filters as options, and a go-to-page box. The page count shows only when there is more than one
  page. An empty list says so in the body; it is not a button.
- **No inactive buttons.** A button that would do nothing for this viewer is left out, as CLAUDE.md
  already requires.
- **Text.** No arrow bullets. No sentence that explains why the screen is designed the way it is.

## Architecture

### Engine (`internal/gameplay/engine/ui/dialog/`)

- **`DialogStyle`.** A `@ConfigSerializable` record read from the new
  `game-config/menu-config/dialog-style.yml`. It holds:
  - the button width and body width;
  - the hex colour for each role, plus label grey, value white, key gold, success green and error red;
  - the list page size.

  It is reached through a `Supplier<DialogStyle>`, since `/hs reload` swaps it, and is registered in
  `registerConfigs()`.
- **`ButtonRole`.** An enum: `OPEN`, `ACTION`, `SETTING`, `IRREVERSIBLE`, `EXIT`, `PAGING`, `ROW`.
  `MenuDialogs.button(role, label, handler)` builds the button at the style's width and wraps the
  label in the role's colour. A row's label keeps the colours of its parts.
- **`MenuDialogs.create`** takes the exit button separately and builds
  `multiAction(buttons).columns(1).exitAction(exit)`. The old `create` overloads go once every screen
  has moved.
- **`Breadcrumb`.** `Breadcrumb.title(area, subject)` renders the title from the style.
- **`StatusLine`.** An optional first body element, success or error, passed when a screen is
  rebuilt.
- **Navigation.** Every screen implements `NavigableMenu`, confirmations included, and gains
  `@NotNull Component subject()`, which the next screen's Back label names.
  - `MenuNavigator.back` is the exit action of every screen that isn't a root.
  - `MenuNavigator.complete(player, StatusLine, target)` drops the confirmation the player came from,
    and reopens either `target` (if it is on the trail) or the screen under the confirmation, with
    the status line at the top.
  - This replaces the hard-coded Back targets that half the screens carry today.

### Lists

`ListScreen<T>` is a base class holding:

- the find text;
- a selection for each filter;
- the sort;
- the page.

It renders the count and the inputs; the subclass gives the items, the filters and how to draw a row.

- **Filtering is in memory.** Cases, voids and unpaid debts are already held after boot.
- **Paging is by find box, not by slider,** so a 161-page list works.
- **The filter logic is pure,** so it can be rule-tested.

### Text

- **Labels in menu yml lose their colour tags,** because the role supplies the colour. Changing a
  shipped value in place never reaches existing servers, so each restyled label ships under a new
  key. The old keys stay in operators' files, unread.
- **Button widths move into `dialog-style.yml`.** The 120 per-menu `*-width` keys are removed from
  the shipped files and the records.
- **Every list's page-info line is config.** The clue and suspect lists currently have it
  hard-coded in Java.

### New screens

Each screen keeps its existing command, and Home opens it too.

| Screen | Command | Permission | Holds |
|---|---|---|---|
| Home | `/hs` | everyone | one button per area the viewer may use |
| My Status | `/hs me` | `record.criminal.self` | wanted level and points, next sentence, fines charged at jailing, debts with Pay, kill counts (per victim and total, from `kill-limit-config.yml`), consent switch, duel challenge, turn yourself in |
| My Debts | `/debt` | `debt` | each unpaid fine, its levy date, what's paid and what's left; Pay All |
| Player file | `/hs player <name>` | `record.criminal.other` | the player's record summary; cases in every role with a role filter; wanted points; jail history; debts; and the staff actions the viewer may use |
| Outstanding debts | `/hs debts` | `debt.others` | every unpaid debt, filterable by player and government, sorted by largest, oldest or payment in progress |
| Debt detail | from either list | as the list | every `FineDebt` field; links to the player's file and the jailing |
| Emergency calls | `/hs calls` | `detective` | unanswered reports, each opening its claim screen; revives the unused `EmergencyDetailMenu` |
| Duel challenge and incoming duel | `/hs duel` | `duel` | the challenge form; the incoming duel with Accept, and Decline in the exit slot |
| Case admin | from the case screen | `admin.tools` | status option, detectives (add and remove), progress, delete with the same preview a void shows |
| Replay controls | `/hs replay` | `replay` | pause or resume, direction, camera, watch from a player, stop, speed |
| Settings | `/hs settings` | everyone | step tracker, consent, performance mode |

The player file's staff actions use the commands that exist today:

- file charges;
- send to jail;
- clear wanted points;
- track;
- forgive all debts;
- adjust a sentence;
- release.

Each one gets a confirmation screen.

### Restyled screens

All 47, in one pass per area: cases, records and wanted, jail, voids, tools. These are the bugs
from the audit that each pass fixes:

- **Back and Cancel.**
  - Search results have no Back.
  - Audit returns past the screen it was opened from.
  - Void Charge's Cancel skips the charge.
  - Cancel on the jail and escort screens closes everything.
  - Wanted-list paging pushes each page onto the trail.
- **Wrong text.**
  - The escort screen names the officer as the person escorted.
  - Distances read "12m blocks".
  - Confirm Jailing names neither the suspect nor the jail.
- **Buttons that misbehave.**
  - Empty lists are clickable rows.
  - Wanted rows do nothing for anyone but officers.
  - A case opened by command shows Back but closes.
- **Hard-coded English in Java.**

## Data

`record_voids` gains a review state:

- `reviewed_at_epoch_ms BIGINT NULL`
- `reviewed_by_unique_identifier VARCHAR(36) NULL`

A void with no review time is to review. Mark Upheld sets both fields. The Voided list opens on
"to review", oldest first.

The table has shipped, so this needs migration V8, alongside the change to `tables.sql`.
Migrations run before the tables are created, so V8 must do nothing when `record_voids` doesn't
exist yet. A fresh server then gets the columns from `tables.sql`.

`RecordVoid` gains the two fields. `RecordVoids` gains `toReview()`.

## Conventions

- **Configuration:** `dialog-style.yml` and every new or renamed key ship with comments. Labels whose
  text changes get new keys.
- **Dialogs:** buttons are made only through `MenuDialogs`. `DialogWiringTest` is extended:
  - no `ActionButton.Builder.width` call outside `MenuDialogs`;
  - every screen implements `NavigableMenu`;
  - every `create` call passes an exit button.
- **Commands:** new beans added to `registerCommands()`. A bare `/hs` opens Home instead of help.
- **Localisation:** names through `PlayerNames`, cases through `CaseReference`, durations through
  `DurationUtil.format`, money through `Cents`.
- **Database:** migration V8 and the schema snapshot, as above.
- **Threading:** list filtering runs on the main thread, over memory. A voided case's rows load
  through `loadOneDtoAsync`, as today.

## Testing

- **Rule tests:**
  - list filtering, sorting and paging (`ListScreen` logic);
  - duration and fine parsing and refusal;
  - `MenuNavigator.complete` landing on the right screen;
  - Home's buttons for each combination of permissions;
  - the review-state filter on voids.
- **Wiring tests:**
  - the `DialogWiringTest` extensions above;
  - `ShippedConfigTest` for `dialog-style.yml` and every renamed key;
  - `ConventionTest` for the new commands and permissions.
- **Database tests:** V8 on a database with `record_voids`, and on one without it.
- **Live server:** TESTING.md's dialog check grows to cover the new screens. A person must check each
  screen's layout in game, since nothing automated can see it.

## Rollout

One stack per phase. Each branch builds on its own.

1. **Engine.** `DialogStyle`, `ButtonRole`, the new `create`, `Breadcrumb`, `StatusLine`,
   `MenuNavigator.complete`, and `ListScreen`, with tests. No screen changes yet.
2. **Restyle.** Every existing screen moves to the engine, one area per branch, fixing that area's
   bugs. The old `create` overloads and the per-menu width keys go at the end.
3. **Hubs.** Home, My Status, My Debts, the player file, and outstanding debts and their detail.
   Migration V8 and Mark Upheld.
4. **Remaining screens.** Emergency calls, duels, case admin, replay controls, settings.
5. **Clean up.** Delete `NoticeDialog`, the unused config files and dead keys.

## Known limitations

- **Customised labels revert.** Operators who changed a button label have to re-apply it under the
  new key. This is the cost of shipping changed text under new keys, which is how it reaches
  existing servers at all.
- **Tall screens.** One column makes the case screen up to 10 buttons tall. The dialog scrolls.
- **Fixed button look.** Button backgrounds stay the vanilla texture; only label colour changes.
- **No help text under fields.** Paper's dialog inputs have none, so format hints live in the
  label or the body.
- **Only text-based, server-side filtering.** There is no client-side search; a list is filtered
  when the player presses Apply.
