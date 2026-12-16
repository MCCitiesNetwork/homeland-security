# Dialog Overhaul Implementation Plan

**Goal:** All 47 dialogs share one layout, Back always returns to the previous screen, results show on screen, and the missing screens exist.
**Spec:** `docs/superpowers/specs/2026-11-11-dialog-overhaul-design.md`

> Superseded for logging by the class-shape stage's part B: `DialogStyle` takes a
> `java.util.logging.Logger`, and nothing takes a `ComponentLogger`. The code below is kept as it
> was planned.

## Stack

One stack, made with `gh stack`, on `master`. Each branch passes `./gradlew build` on its own.

| Branch | Tasks | Deliverable |
|---|---|---|
| `dialogs/1-engine` | 1 to 6 | style file, button roles, exit slot, breadcrumb, status line, navigator completion, list logic, typed amounts |
| `dialogs/2-cases` | 7 | case screens on the engine |
| `dialogs/3-records` | 8 | record and wanted screens on the engine |
| `dialogs/4-jail` | 9 | jail screens on the engine |
| `dialogs/5-audit` | 10 | search, audit and void screens on the engine |
| `dialogs/6-lock-in` | 11, 12 | tools and replay screens; old layout removed; wiring checks |
| `dialogs/7-hubs` | 13 to 17 | void review state, Home, My Status, My Debts, outstanding debts |
| `dialogs/8-player-file` | 18, 19 | player file and its staff actions; case find and closed-case filters |
| `dialogs/9-screens` | 20 to 24 | emergency calls, duels, case admin, replay controls, settings |
| `dialogs/10-cleanup` | 25 | dead screens and config removed, docs updated |

Paths below are relative to `src/main/java/net/democracycraft/homelandSecurity/internal/gameplay/engine/ui/` unless they start with `src/`. Configs are relative to `src/main/resources/game-config/menu-config/`.

The rules every task follows:

- Every new or changed yml key has a comment above it.
- A label whose text changes ships under a new key.
- No `→` and no explanatory flourishes in any text.
- Names go through `PlayerNames`, cases through `CaseReference`, durations through `DurationUtil.format`, money through `Cents`.

---

# Phase 1: engine

## Task 1: The dialog style file

**Files:**
- Create `config/DialogStyleSettings.java`, `config/DialogStyle.java` and `dialog-style.yml`.
- Modify `HomelandSecurity.registerConfigs()`, adding a `getDialogStyle()` getter.
- Test: `src/test/.../internal/gameplay/engine/ui/config/DialogStyleTest.java`.

**Interfaces:**

```java
@ConfigSerializable
public record DialogStyleSettings(
        @Setting("button-width") int buttonWidth,
        @Setting("body-width") int bodyWidth,
        @Setting("list-page-size") int listPageSize,
        @Setting("open-colour") String openColour,
        @Setting("action-colour") String actionColour,
        @Setting("setting-colour") String settingColour,
        @Setting("irreversible-colour") String irreversibleColour,
        @Setting("exit-colour") String exitColour,
        @Setting("paging-colour") String pagingColour,
        @Setting("label-colour") String labelColour,
        @Setting("value-colour") String valueColour,
        @Setting("key-colour") String keyColour,
        @Setting("success-colour") String successColour,
        @Setting("error-colour") String errorColour) {}

public final class DialogStyle {
    public DialogStyle(@NotNull DialogStyleSettings settings, @NotNull ComponentLogger logger);
    public @Range(from = 1, to = 1024) int buttonWidth();
    public @Range(from = 1, to = 1024) int bodyWidth();
    public int listPageSize();                 // at least 1
    public @NotNull TextColor colour(@NotNull StyleColour which);
}
public enum StyleColour { OPEN, ACTION, SETTING, IRREVERSIBLE, EXIT, PAGING, LABEL, VALUE, KEY, SUCCESS, ERROR }
```

`DialogStyle` refuses a colour that isn't `#RRGGBB`. It uses the shipped value instead and logs a warning naming the key, the value and the fix: "Write a hex colour like #00AAFF". A width outside 1 to 1024 falls back to 300 with a warning. The shipped values are the spec's.

- [ ] Write the failing test:

```java
class DialogStyleTest {

    private final ComponentLogger logger = mock(ComponentLogger.class);

    private static DialogStyleSettings shipped() {
        return new DialogStyleSettings(300, 300, 7, "#00AAFF", "#7BE3D2", "#F4B862", "#FF8080",
                "#9AA4BA", "#66CCFF", "#9AA4BA", "#EEF1F8", "#FFD98C", "#84DCA3", "#FF8080");
    }

    @Test
    @DisplayName("reads each colour as written")
    void readsEachColour() {
        DialogStyle style = new DialogStyle(shipped(), logger);
        assertThat(style.colour(StyleColour.OPEN)).isEqualTo(TextColor.color(0x00AAFF));
        assertThat(style.colour(StyleColour.KEY)).isEqualTo(TextColor.color(0xFFD98C));
        assertThat(style.buttonWidth()).isEqualTo(300);
    }

    @Test
    @DisplayName("refuses a malformed colour, uses the shipped one, and names the fix")
    void refusesAMalformedColour() {
        DialogStyleSettings broken = new DialogStyleSettings(300, 300, 7, "blue", "#7BE3D2", "#F4B862",
                "#FF8080", "#9AA4BA", "#66CCFF", "#9AA4BA", "#EEF1F8", "#FFD98C", "#84DCA3", "#FF8080");
        DialogStyle style = new DialogStyle(broken, logger);
        assertThat(style.colour(StyleColour.OPEN)).isEqualTo(TextColor.color(0x00AAFF));
        verify(logger).warn(argThat((String message) -> message.contains("open-colour") && message.contains("#00AAFF")));
    }

    @Test
    @DisplayName("refuses a width outside 1 to 1024")
    void refusesABadWidth() {
        DialogStyleSettings wide = new DialogStyleSettings(5000, 0, 0, "#00AAFF", "#7BE3D2", "#F4B862",
                "#FF8080", "#9AA4BA", "#66CCFF", "#9AA4BA", "#EEF1F8", "#FFD98C", "#84DCA3", "#FF8080");
        DialogStyle style = new DialogStyle(wide, logger);
        assertThat(style.buttonWidth()).isEqualTo(300);
        assertThat(style.bodyWidth()).isEqualTo(300);
        assertThat(style.listPageSize()).isEqualTo(1);
    }
}
```

  Adjust the `warn` matcher to whichever logger call the class makes. Check what `StyledLog` offers first, and use it if it takes a `ComponentLogger`.

- [ ] Run `./gradlew test --tests "*DialogStyleTest"` and expect FAIL: the classes do not exist.
- [ ] Implement the classes, then `dialog-style.yml` under `ConfigFolder.MENU_CONFIGS`, with a comment on every key.
  - Register it with `registerTransform(..., DialogStyleSettings.class, s -> new DialogStyle(s, getComponentLogger()), ...)`, the same way `JailMineConfig` is registered.
  - Add the getter, throwing `IllegalStateException("DialogStyle is not initialized yet.")`.
- [ ] Run the test, then `./gradlew test --tests "*ShippedConfigTest"`. Expect both to pass.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Hold every dialog colour and width in one style file`.

## Task 2: Buttons by role, the exit slot and one column

**Files:**
- Create `dialog/menu/ButtonRole.java`.
- Modify `dialog/menu/MenuDialogs.java` and `dialog/menu/MenuButton.java`.
- Test: `src/test/.../dialog/menu/ButtonLabelsTest.java`.

**Interfaces:**

```java
public enum ButtonRole {
    OPEN, ACTION, SETTING, IRREVERSIBLE, EXIT, PAGING, ROW;
    /** The label as the button shows it: the role's colour, bold for OPEN, ACTION and IRREVERSIBLE; ROW keeps its parts' colours. */
    public @NotNull Component render(@NotNull Component label, @NotNull DialogStyle style);
}

// MenuDialogs, added:
public static @Nullable MenuButton button(@NotNull Supplier<DialogStyle> style, @NotNull ButtonRole role,
        @Nullable Component label, @Nullable Component tooltip, @NotNull Consumer<DialogContext> handler);
public static @NotNull MenuButton exit(@NotNull Supplier<DialogStyle> style, @NotNull Component label,
        @NotNull Consumer<DialogContext> handler);
public static @NotNull Dialog screen(@NotNull Component title,
        @NotNull List<? extends @Nullable DialogBody> body,
        @NotNull List<? extends @Nullable DialogInput> inputs,
        @NotNull List<? extends @Nullable MenuButton> buttons,
        @NotNull MenuButton exit);
```

`screen` builds `DialogType.multiAction(buttons).columns(1).exitAction(exit)`, and `notice(exit)` when there are no buttons. Escape runs the exit action. A `null` label gives a `null` button, so it is left out. The width comes from the style. The old `create`, `button` and `closeButton` stay until task 11.

- [ ] Write the failing test. `render` is plain Adventure, so it runs without a server:

```java
class ButtonLabelsTest {

    private final DialogStyle style = new DialogStyle(DialogStyleTest.shipped(), mock(ComponentLogger.class));

    @Test
    @DisplayName("each role colours its label, and the three that act are bold")
    void eachRoleColoursItsLabel() {
        Component open = ButtonRole.OPEN.render(Component.text("Suspects"), style);
        assertThat(open.color()).isEqualTo(TextColor.color(0x00AAFF));
        assertThat(open.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);
        assertThat(ButtonRole.EXIT.render(Component.text("Back"), style).decoration(TextDecoration.BOLD))
                .isNotEqualTo(TextDecoration.State.TRUE);
    }

    @Test
    @DisplayName("a row keeps the colours of its parts")
    void aRowKeepsItsColours() {
        Component row = Component.text("00f3", NamedTextColor.WHITE).append(Component.text(" | ", NamedTextColor.DARK_GRAY));
        assertThat(ButtonRole.ROW.render(row, style)).isEqualTo(row);
    }
}
```

  Make `DialogStyleTest.shipped()` package-visible static, or move it to a fixture.

- [ ] Run `./gradlew test --tests "*ButtonLabelsTest"` and expect FAIL.
- [ ] Implement. `DialogWiringTest` has to accept the new methods: they call `ActionButton.Builder.build()` inside `MenuDialogs`, which is allowed, and the test only scans menus.
- [ ] Run the tests, then `./gradlew build`.
- [ ] Live check with `./gradlew runServer`, after task 7 gives a screen to look at: the exit button sits alone below the grid, Escape does the same as the exit button, and every button is the same width.
- [ ] Commit: `Give every dialog one column and an exit slot`.

## Task 3: Breadcrumb titles and the status line

**Files:**
- Create `dialog/menu/Breadcrumb.java` and `dialog/menu/StatusLine.java`.
- Test: `src/test/.../dialog/menu/BreadcrumbTest.java`.

**Interfaces:**

```java
public final class Breadcrumb {
    public static @NotNull Component title(@NotNull DialogStyle style, @NotNull Component area, @NotNull Component subject);
}
public record StatusLine(boolean success, @NotNull Component text) {
    public static @NotNull StatusLine ok(@NotNull Component text);
    public static @NotNull StatusLine error(@NotNull Component text);
    public @NotNull DialogBody body(@NotNull DialogStyle style);   // "✔ " or "✘ " plus the text, in the success or error colour, at the body width
}
```

`title` renders `AREA` in bold OPEN colour, then ` » ` in dark grey, then the subject in the value colour. The area is upper-cased by the caller's config, not by code.

- [ ] Write the failing test: the title's three children have the expected colours and text, and `StatusLine.error(text("Reason is required.")).body(style)` holds the error colour. `DialogBody` needs the server's registry, so test the component the body is built from. Expose `StatusLine.component(style)`.
- [ ] Run `./gradlew test --tests "*BreadcrumbTest"` and expect FAIL.
- [ ] Implement.
- [ ] Run the tests, then `./gradlew build`.
- [ ] Commit: `Name the area in every dialog title, and show results at the top`.

## Task 4: Back and results through the navigator

**Files:**
- Modify `dialog/nav/NavigableMenu.java` and `dialog/nav/MenuNavigator.java`.
- Test: `src/test/.../dialog/nav/MenuNavigatorTest.java`.

**Interfaces:**

```java
// NavigableMenu, added:
@NotNull Component subject();                            // what "« Back to ..." names
default boolean isConfirmation() { return false; }       // dropped from the trail by complete()
default @NotNull NavigableMenu withStatus(@NotNull StatusLine status) { return reopen(); }

// MenuNavigator, added:
public static @NotNull Component backLabel(@NotNull Player player, @NotNull Component closeLabel, @NotNull Component backPrefix);
public static void complete(@NotNull Player player, @NotNull StatusLine status);
public static void complete(@NotNull Player player, @NotNull StatusLine status, @NotNull Class<? extends NavigableMenu> target);
```

`complete` pops every confirmation at the top of the trail. If `target` is given and is on the trail, it pops down to the nearest instance of it. It then shows `withStatus(status)` of the screen left on top. If nothing is left, it closes. `backLabel` is the close label on a root, and the back prefix plus the previous screen's `subject()` otherwise.

- [ ] Write the failing tests, with Mockito `Player` mocks (`getUniqueId`, and verify `showDialog`) and a small fake `NavigableMenu` that records `withStatus`. Cover:
  - a confirmation is dropped and the screen under it is shown with the status;
  - with a target, the trail is cut to the target;
  - a target not on the trail falls back to the screen under the confirmation;
  - an empty trail closes;
  - `backLabel` names the previous subject, and says Close on a root.
- [ ] Run `./gradlew test --tests "*MenuNavigatorTest"` and expect FAIL.
- [ ] Implement. Every existing `NavigableMenu` gets a `subject()`. Phase 2 sets the real one, so return the current title text for now.
- [ ] Run the tests, then `./gradlew build`.
- [ ] Commit: `Return to the right screen after an action, with what happened at the top`.

## Task 5: List logic

**Files:**
- Create `dialog/list/ListQuery.java`, `dialog/list/ListPage.java` and `dialog/list/ListFilter.java`.
- Test: `src/test/.../dialog/list/ListQueryTest.java`.

**Interfaces:**

```java
public record ListFilter<T>(@NotNull String key, @NotNull Component label, @NotNull Predicate<T> test) {}
public record ListPage<T>(@NotNull List<T> items, int matches, int total, int page, int pages) {
    public boolean showsPageCount() { return pages > 1; }
}
public record ListQuery<T>(@NotNull String find, @NotNull List<ListFilter<T>> filters,
                           @NotNull Comparator<T> order, int page) {
    public @NotNull ListPage<T> apply(@NotNull Collection<T> all, @NotNull Function<T, String> searchable, int pageSize);
}
public static @NotNull Optional<Integer> parsePage(@NotNull String typed, int pages);   // on ListQuery
```

`find` matches case-insensitively against `searchable`. All filters must pass. A page beyond the last is clamped to the last.

- [ ] Write the failing tests, with 20 records that each have distinct values. Cover:
  - find narrows the matches;
  - two filters combine;
  - the order holds;
  - page 2 of a page size of 7 holds items 8 to 14;
  - a page past the end clamps;
  - `parsePage("abc", 5)`, `parsePage("0", 5)` and `parsePage("6", 5)` are empty, and `parsePage(" 3 ", 5)` is 3;
  - `showsPageCount` is false for one page.
- [ ] Run `./gradlew test --tests "*ListQueryTest"` and expect FAIL.
- [ ] Implement.
- [ ] Run the tests, then `./gradlew build`.
- [ ] Commit: `Find, filter and page long lists`.

## Task 6: Typed durations and fines

**Files:**
- Create `dialog/form/TypedAmounts.java`.
- Test: `src/test/.../dialog/form/TypedAmountsTest.java`.

**Interfaces:**

```java
public sealed interface Parsed<T> permits Parsed.Ok, Parsed.Refused {
    record Ok<T>(@NotNull T value) implements Parsed<T> {}
    record Refused<T>(@NotNull String typed) implements Parsed<T> {}
}
public final class TypedAmounts {
    public static @NotNull Parsed<Duration> duration(@NotNull String typed);   // DurationParserUtil.parse; blank or zero is refused
    public static @NotNull Parsed<Long> wholeDollarsAsCents(@NotNull String typed);   // "420", "$420"; no decimals, no negatives, at most 1,000,000
}
```

`DurationParserUtil.parse` throws on text it can't read, and the library has no other way to ask. So `duration` catches that library's exception at this one place and returns `Refused`. Nothing else in the plugin catches it. The refusal text, such as "Write 30m for minutes, 2h for hours or 1d for days", lives in each form's yml.

- [ ] Write the failing tests:
  - `30m`, `2h`, `1d` and ` 15m ` parse;
  - `thirty`, blank and `0m` are refused;
  - `420` and `$420` parse to 42,000 cents;
  - `99.50`, `-5` and `1000001` are refused.
- [ ] Run `./gradlew test --tests "*TypedAmountsTest"` and expect FAIL.
- [ ] Implement.
- [ ] Run the tests, then `./gradlew build`.
- [ ] Commit: `Read typed durations and whole-dollar fines`.

---

# Phase 2: restyle every screen

Each task moves one area's screens to the engine. For every screen in the task:

- **Layout.** Build with `MenuDialogs.screen` and `Breadcrumb.title`, and put the exit button in the exit slot with `MenuNavigator.backLabel`.
- **Buttons.** Use `MenuDialogs.button(style, role, ...)` in the spec's order.
- **Navigation.** Implement `NavigableMenu`, with `subject()` and `withStatus`. A confirmation sets `isConfirmation()`.
- **Config.** Move its labels to new uncoloured keys; remove its `*-width` keys from its yml, its settings record and its config class; and put the page-info line in config.
- **Results.** Replace each close-and-chat result with `MenuNavigator.complete`, except actions that put the player in the world.

Run `./gradlew build` after each task. Then live-check each screen in the task with `./gradlew runServer`:

- the title names the case or player;
- every button is the same width, in one column;
- the exit sits alone at the bottom;
- Back returns to the previous screen;
- a result shows its status line.

## Task 7: Case screens

**Screens:**
- `CaseBoardMenu`, `CaseSectionMenu`, `ClaimCaseConfirmMenu`, `MurderInvestigationMenu`, `LockedFeatureNotificationDialog`
- `MurderInvestigationClueListMenu`, `InvestigationItemClueMenu`, `InvestigationCorpseClueMenu`
- `MurderInvestigationSuspectListMenu`, `SuspectDetailMenu`, `AttackListMenu`, `WeaponAttackMenu`
- `InvestigationStepsMenu`, `StepDetailMenu`, `VoidCaseConfirmMenu`

**Fixes:**
- **Claiming.**
  - An unclaimed row opens `ClaimCaseConfirmMenu` instead of claiming on click.
  - Claim completes onto the case screen with "You claimed this case."
- **A case opened by command** is a root, so its exit is Close, and Solve completes onto the board.
- **Other detectives' rows** open the case read-only for `investigation.active.all`. They use `openForReview` with `mayChange` false unless the viewer has override.
- **Paging.** Clue, suspect and attack lists use `ListQuery` and put paging after the rows. Their page-info lines move from Java into yml.

- [ ] Rule test: `CaseBoardRows.mayOpen(viewer permissions, case)` covers active.all, override and neither.
- [ ] Commit: `Put the case screens on one layout`.

## Task 8: Record and wanted screens

**Screens:**
- `CriminalRecordMenu`, `PoliceRecordMenu`, `RecordInvestigationListMenu`, `RecordInvestigationEntryMenu`, `LoadingRecordMenu`
- `WantedLevelHistoryMenu`, `WantedEntryMenu`, `VoidChargeConfirmMenu`
- `WantedCreateMenu`, `WantedBoardMenu`, `WantedListMenu`

**Fixes:**
- **`WantedCreateMenu`** uses one jail-time text box and a fine text box through `TypedAmounts`. A refused value re-shows the form with what was typed and an error status line.
  - New keys replace `sentence-amount-*`, `sentence-unit-*` and `fine-amount-*`.
  - `POINTS_PER_CHARGE` stays 1.
- **Cancel and Back.**
  - Void Charge's Cancel returns to the charge.
  - Audit's Back returns to the screen it was opened from: everything is on the trail now.
- **Wanted list.** Paging replaces the screen instead of pushing a new one. A row opens the player's criminal record; task 18 changes this to the player file.
- **Criminal Record's** two hard-coded buttons move to yml.

- [ ] Rule test: the form's checks. A blank reason, `thirty` for time and `9.5` for fine each give an error naming that field.
- [ ] Commit: `Put the record and wanted screens on one layout`.

## Task 9: Jail screens

**Screens:**
- `JailListMenu`, `JailConfirmMenu`, `ProcessingRoomListMenu`, `ProcessingRoomConfirmMenu`
- `SurrenderConfirmMenu`, `BailMenu`, `JailSentenceMenu`, `JailHistoryMenu`, `JailEntryMenu`

**Fixes:**
- **`JailConfirmMenu`.**
  - It names the suspect and the jail in its title and body.
  - Its reason is pre-filled from the charges, as now.
  - Its time box is pre-filled from `WantedChargeLedger.outstandingSentenceMinutes` and read with `TypedAmounts`.
  - Its Cancel returns to the jail list.
- **The escort screen** names the player being escorted, not the officer, and its Cancel returns to the room list.
- **Room distances** are formatted once ("12 blocks").
- **`JailHistoryMenu`'s** "N/A" and "Finished" move to yml.

- [ ] Commit: `Put the jail screens on one layout`.

## Task 10: Search, audit and void screens

**Screens:**
- `AdminSearchMenu`, `AdminSearchResultMenu`, `AuditEntryMenu`
- `VoidedListMenu`, `VoidDetailMenu`, `ReinstateVoidConfirmMenu`, `DeleteVoidedCaseConfirmMenu`

**Fixes:**
- **Search results** get a Back, and New Search keeps the name.
- **The audit source label** moves from Java to yml.
- **The void screens** keep their behaviour; only the layout and colours change.

- [ ] Commit: `Put the search, audit and void screens on one layout`.

## Task 11: Tool and replay screens

**Screens:** `ClueSearchInitMenu`, `InvestigationScannerToolMainMenu`, `ReplaySettingsMenu`.

- [ ] Commit: `Put the tool and replay screens on one layout`.

## Task 12: Keep the layout from drifting

**Files:**
- Modify `MenuDialogs`, removing the old `create`, `button` and `closeButton`.
- Modify `src/test/.../wiring/DialogWiringTest.java`.

- [ ] Write the failing checks in `DialogWiringTest`, which reads the same bytecode as its current check:
  - no menu calls `ActionButton$Builder.width`;
  - every concrete `MenuDialog` implements `NavigableMenu`;
  - no menu calls `DialogType.multiAction`.

  Each check's failure message names the rule and what to use instead. Before task 12 they would fail across most screens. After tasks 7 to 11 they pass.
- [ ] Remove the old `MenuDialogs` overloads and any leftover `*-width` keys. `ShippedConfigTest` shows anything still unread.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Refuse a dialog built outside the shared layout`.

---

# Phase 3: hubs

## Task 13: Review state for voids

**Files:**
- Create `src/main/resources/migrations/V8__add_void_review.sql`.
- Modify:
  - the `MigrationStep` in `HomelandSecuritySchemaMigrator.STEPS`;
  - `tables.sql` and the schema snapshot;
  - `RecordVoidRow`, `RecordVoid`, `RecordVoidMapper` (`markUpheld`), `RecordVoids` (`toReview()`), `RecordVoider` (`uphold(Player, UUID)`);
  - `VoidDetailMenu` (Mark Upheld button) and `VoidedListMenu` (filters through `ListQuery`, opening on "to review", oldest first).
- Tests: `MigrationsIT`, or the existing migration IT, and `RecordVoidPersistenceIT`.

V8 adds `reviewed_at_epoch_ms BIGINT NULL` and `reviewed_by_unique_identifier VARCHAR(36) NULL`. It must do nothing when `record_voids` doesn't exist. Use the guard the existing migrations use for that case; read V1 to V7 first.

- [ ] Write the failing tests:
  - V8 runs on a database with `record_voids` and adds both columns;
  - V8 runs on an empty database without error;
  - a void round-trips its review fields;
  - `markUpheld` returns 1 once and 0 a second time.
- [ ] Run them (Docker running) and expect FAIL.
- [ ] Implement, including Mark Upheld. Refuse it while `recordsErased` is false, the same as Reinstate.
- [ ] Run `./gradlew build`.
- [ ] Commit: `Let a reviewer mark a void upheld, and list only those left to review`.

## Task 14: Home

**Files:**
- Create `dialog/game/home/HomeMenu.java`, `config/home/HomeMenuSettings.java`, `config/home/HomeMenuConfig.java`, `home-menu.yml` and `internal/command/HomeCommand.java`, which adds a handler to the root builder with no literal.
- Test: `HomeEntriesTest`.

**Interfaces:** `HomeEntries.of(Predicate<String> hasPermission)` returns the ordered list of `HomeEntry` values the viewer may use.

- [ ] Write the failing test: a plain player sees My Status, My Debts, Duel and Settings. A detective also sees Case Board and Emergency Calls. An officer also sees Most Wanted. Staff also see Look Up a Player, Outstanding Debts and Voided.
- [ ] Implement. Each entry's count comes from the manager it names.
- [ ] Commit: `Open a home screen on /hs`.

## Task 15: My Status

`/hs me` and Home both open it.

- **Body:** wanted level and points, next sentence, fines charged at jailing, and unpaid debts.
- **Kill counts:** per victim and in total, from `KillLimitManager` and `kill-limit-config.yml`. Add a read method on the manager if none exists.
- **Buttons:** Wanted Points (the existing history screen, scoped to self), My Debts, Challenge to a Duel, Turn Yourself In (shown only where surrender applies), and a Consent switch using the existing consent setter.

- [ ] Rule test: the kill-count read.
- [ ] Commit: `Show a player's whole status on one screen`.

## Task 16: My Debts

`/debt` opens the screen; `/debt pay` stays. It lists each unpaid `FineDebt` and how much of it is left. Pay All opens a confirmation that states what the balance covers, then pays through the existing pay path and completes back with the result.

- [ ] Rule test: what the confirmation states for a balance below, equal to, and above the debt.
- [ ] Commit: `List a player's debts and let them pay from a screen`.

## Task 17: Outstanding debts

`/hs debts` and Home both open it, behind `homelandsecurity.debt.others`.

- **The list** uses `ListQuery` over `FineDebts`' unsettled debts. It can be searched by player, filtered by government, and sorted by largest, oldest, or payment in progress.
- **Debt detail** shows every `FineDebt` field and links to the player's file and the jailing.

- [ ] Rule test: the sorts and the government filter.
- [ ] Commit: `List every outstanding debt for staff`.

---

## Task 18: Player file

`/hs player <name>` and Home's Look Up both open it.

- **Body:** the record summary.
- **Buttons:**
  - Cases, as one `ListQuery` list across suspect, victim and detective roles, with a role filter.
  - Wanted Points, Jail History and Debts.
  - The staff actions the viewer may use. Each has its own confirmation and calls what its command calls today:
    - File Charges and Send to Jail (the existing screens);
    - Track;
    - Clear Wanted Points (wanted clear);
    - Forgive All (debt forgive);
    - Adjust Sentence and Release (admin sentence and release).
- **Staff routing:** for staff, `/hs record criminal <player>` and `/hs record police <player>` open the player file. Players keep `/hs record criminal` for themselves.
- **Wanted rows** open the player file.

- [ ] Rule tests: which actions show for which permissions; the role filter.
- [ ] Commit: `Give staff one file per player`.

## Task 19: Find a case, and filter closed cases

- **The board's find box** takes a case reference, which opens the case, or a name, which lists every case naming that player.
- **The Closed section** uses `ListQuery`: it opens on the last 30 days, with find, a date filter, a result filter and a go-to-page box.

- [ ] Rule test: a reference match opens the case; a name match lists the cases; the date filter boundaries.
- [ ] Commit: `Find any case from the board, and filter closed cases`.

---

# Phase 4: remaining screens

## Task 20: Emergency calls

`/hs calls` and Home both open it. The screen lists unanswered reports from `EmergencyManager`, and each row opens its claim screen. This replaces the unused `EmergencyDetailMenu`, which is deleted in task 25.

- [ ] Commit: `List unanswered emergency calls on a screen`.

## Task 21: Duels

- **Challenge:** the challenge form takes a player name, shows the duel's length from `duel-config.yml`, and states that neither player can be in a fight.
- **Incoming:** an incoming challenge opens a screen for the challenged player, with Accept, and Decline in the exit slot. It expires with `request-expiry-seconds`.
- **Commands:** `/hs duel accept` and `/hs duel decline` stay.

- [ ] Commit: `Challenge and answer duels on screen`.

## Task 22: Case admin

The case screen shows a Case Admin button with `admin.tools`.

- **Status:** a status option, saved with the existing admin status path.
- **Detectives:** an add box and remove confirmations.
- **Progress:** shown.
- **Delete:** a preview first, built with the same eraser preview the void uses, then a confirmation.

- [ ] Commit: `Run a case's admin tools from its screen`.

## Task 23: Replay controls

Complete `ReplaySettingsMenu` with:

- Pause or Resume;
- Direction;
- Camera;
- Watch From a Player, using the existing spectate;
- Stop;
- Speed, the only slider.

- [ ] Commit: `Control a replay fully from its screen`.

## Task 24: Settings

`/hs settings` and Home both open it. It has checkboxes for the step tracker, consent and performance mode, each saved through its existing command's setter.

- [ ] Commit: `Change personal settings on one screen`.

# Phase 5: clean up

## Task 25: Clean up and document

- **Delete:** `NoticeDialog`, `EmergencyDetailMenu`, `emergency-detail-menu-config.yml`, `notice-dialog.yml`, the unread `investigation-detail-menu.yml` keys, and every key `ShippedConfigTest` reports as unread.
- **`CLAUDE.md`:** rewrite the "Dialog menus" section to cover the exit slot, button roles, `dialog-style.yml`, `MenuNavigator.complete`, `ListQuery` and `TypedAmounts`.
- **`TESTING.md`:** update the dialog count and the live checks.
- **Memory:** update `hs-button-design-system` to the new spec.

- [ ] Run `./gradlew build`.
- [ ] Commit: `Remove the old dialog pieces and document the layout`.
