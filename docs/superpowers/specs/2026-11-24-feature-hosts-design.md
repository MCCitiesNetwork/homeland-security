# Feature hosts: no screen or command takes the whole plugin

## Goal

Finish stage 2 of the playbook alignment. About 130 dialog and command classes, and 29 tool and
scene classes, took the `HomelandSecurity` class whole. A class that does can reach anything in it,
so nothing says what it uses, and it cannot be built without a server.

## Why not the way the rest was done

Outside the dialogs, a class takes a `Supplier` for each thing it reads. That does not work here.
A screen opens other screens, and each of those needs its own things, so a screen would need its
own suppliers and those of every screen it can open. The measured numbers:

- 90 screen classes and 37 command classes used the plugin. The median one read two things off it.
- 86 of the 90 screens passed the plugin on to another class.
- Together they read 99 different things.

## The design

**Each feature has a host: an interface that lists what its classes ask of the plugin.** The plugin
class implements all of them. A class takes its feature's host.

```java
public interface JailHost extends CommandHost, DialogHost {
    @NotNull Plugin plugin();
    @NotNull RecordHost recordHost();
    @NotNull JailingManager jailingManager();
    @NotNull Optional<JailingManager> findJailingManager();
    // ... what the jail screens and commands read, and nothing else
}
```

- **Nothing is wired differently.** A call on a host is a call on the plugin, read at that
  moment. A config swapped by `/hs reload` and a manager built late are seen exactly as before.
  This is the property the `Supplier` rule exists to protect, kept without a `Supplier`.
- **What a feature depends on is written down**, in one file a reviewer can read.
- **A test can fake a host.** It has between 3 and 51 methods. The plugin class has several
  hundred and extends `JavaPlugin`.

### How hosts relate

Read from the code, not chosen: which feature's classes hand the plugin to which other feature's.

- Where feature A hands it to B and B never hands it back, **`AHost extends BHost`**, and A passes
  itself along unchanged. `JailHost extends CommandHost, DialogHost`.
- Where two features hand it to each other, interfaces cannot extend in a circle. **A reaches B by
  name: `plugin.recordHost()`**, which returns the same plugin. Record, jail, investigation, admin
  and fine do this among themselves.
- A parameter that overrides a method of another feature takes that feature's host.

### The fifteen hosts

| Host | Methods | Extends | Reaches by name |
|---|---|---|---|
| `DialogHost` | 4 | | |
| `CommandHost` | 5 | | |
| `ConfigHost` | 6 | | |
| `DuelHost` | 4 | dialog | |
| `SettingsHost` | 6 | dialog | |
| `ReplayHost` | 7 | command | |
| `EmergencyHost` | 7 | dialog, investigation | |
| `SceneHost` | 8 | investigation | |
| `HomeHost` | 8 | admin, command, dialog, duel, emergency, investigation, record, settings | |
| `ToolHost` | 17 | | |
| `FineHost` | 3 | command | record |
| `JailHost` | 15 | command, dialog | record |
| `InvestigationHost` | 31 | command, dialog | admin, record |
| `AdminHost` | 31 | command, config, dialog | fine, investigation, jail, record |
| `RecordHost` | 51 | command, dialog, duel | investigation, jail |

### Confirmations

`ConfirmScreen` held the plugin in a field its subclasses read. So the dialog engine's host would
have answered for everything any confirmation asked: 23 methods from six features. Each of the 19
confirmations now keeps a field of its own, and `DialogHost` has four methods. That is a commit of
its own, before the hosts.

### `ScreenCommand`

It registered a command that opens a screen through `(Player, HomelandSecurity, Placement)`. It is
now generic in the host, so `/hs settings` hands it `SettingsMenu::open` and a `SettingsHost`.

## How it was applied

By a tool built on the compiler, as the earlier stages were. For every expression of the plugin's
type it reads what is called on it, and where it flows: into which parameter, field or return of
which feature. It then writes the fifteen interfaces from the plugin's own method declarations,
changes each parameter and field type, and adds `.plugin()` or `.xHost()` where a value crosses.
171 files changed. Nothing was left to settle by hand. `ScreenCommand` and one doubled edit were
fixed after.

## Tests

- `ConventionTest.nothingTakesTheWholePlugin` fails on any class but `DrivenItemDtoImp` that
  imports the plugin class.
- 22 tests handed over a mock of the whole plugin. A plain mock answers `plugin()` and
  `recordHost()` with null, so they use `fixtures/Plugins.mock()`, which answers with itself.
- The full build, the run server and the live-server tests.

## Known limitations

- **`RecordHost` has 51 methods.** It is the largest feature, with 91 classes. It is honest about
  what they read, and it is a sign the feature could be split.
- **A host is still the plugin behind an interface.** A class can ask only for what its host
  lists, but two classes of one feature share one list. Narrower would be a host per screen.
- **The 22 older tests still mock the whole plugin.** They work. A test written from now on
  should mock the host.
- **A host redeclares a method its parent already has**, such as `plugin()`. It is harmless.
- **`DrivenItemDtoImp` still looks the plugin up through a static.**

## As carried onto the split packages

The design was written before the code moved to `com.minecraftcitiesnetwork.homelandsecurity` and
the large features were split into sub-packages. Carried onto that code, the rule is the same and
a few classes changed host because they changed feature:

- The debt screens moved from `record` to `fine`, so they take `FineHost`. `FineHost` now extends
  `DialogHost` as well, reaches jail and record by name, and `RecordHost` reaches it as
  `fineHost()`.
- The admin search moved from `record.audit` to `investigation.search`, so it takes
  `InvestigationHost`. `VoidCaseConfirmMenu` moved the other way, to `record.voiding`, and takes
  `RecordHost`.
- The command list moved out of the plugin class into `HomelandSecurityCommands`, which hands the
  plugin to every feature's commands. It takes `CommandTreeHost`, which extends every feature's
  host and declares nothing of its own.
- A class the earlier stages had already given a `Plugin` and suppliers, such as
  `InvestigationAccessHelper`, keeps them.

What each host lists, what it extends and which other host it reaches by name are in the host
interfaces themselves, and the reaches by name are held, both ways, by `HostReachTest.CROSSINGS`.
A table of sizes here went stale as hosts grew, so there is none.

A host also gives its classes every method of the hosts it extends: `HomeHost` extends `AdminHost`,
which extends `ConfigHost`, so a Home class can call what admin and config list.

## Held by a test

A review found the hosts narrowed a class only by convention: the `xHost()` crossings composed, so
a jail screen could reach `recordHost().investigationHost().adminHost().reloadHomelandSecurity()`.
`HostReachTest` now reads the bytecode and holds the rule:

- A class takes, in a field, a parameter or a return, only its feature's host, the hosts that host
  extends, and `DialogHost` and `CommandHost`. `CommandTreeHost` is taken by `HomelandSecurityCommands`
  alone.
- It calls methods only on those hosts, and casts to no other. A host reached by name is only handed
  on, to the other feature's class.
- Every crossing, as "feature -> Host", is on a commented list in the test, and a stale entry fails.

Reach was cut where it was cheap. The clue search's start screen moved from `admin` to
`investigation.clue`, beside its settings, so `InvestigationHost.adminHost()` went and the chain above
no longer compiles. The debt owed moved to `CriminalRecordPlaceholders.owedBy(RecordHost, ...)`, the
case screens' stale line takes the menus' settings rather than a host, and the admin host declares
`findFineDebts()` itself: three crossings that each read one value are gone. `AdminHost` lost the
twelve methods only the clue search's screen called, and its `fineHost()`.

`ConventionTest.nothingTakesTheWholePlugin` reads the bytecode too, so an inline qualified name or a
class beside the plugin class fails it.
