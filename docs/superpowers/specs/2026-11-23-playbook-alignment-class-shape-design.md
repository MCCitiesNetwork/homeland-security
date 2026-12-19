# Playbook alignment, stage 2: wiring and class shape

## Goal

Make the plugin's own classes read the way the playbook's `code-style` skill says: accessors
without `get`, the server's `java.util.logging.Logger`, JetBrains nullability annotations on every
signature, final utility classes, and constructors that take what the class uses instead of the
whole plugin.

Nothing a player or an operator can see changes, with one exception named under Logging.

The roadmap is in `2026-11-23-playbook-alignment-build-design.md`. Stage 1 is done.

## Size

Measured on the stage 1 branch.

| What | Count |
|---|---|
| `getX()` methods the project declares, no arguments | 1,189, under 804 distinct names |
| `getX(...)` methods with arguments | 301 |
| Call sites of a `.getX(` method, main and tests | 7,347, plus 132 method references |
| Files that use `ComponentLogger` | 77, at 270 sites |
| Files that take the whole plugin | 278 |
| `plugin.getX()` calls | 1,062 over 161 distinct getters |
| ... of which `plugin.getComponentLogger()` | 178 |
| ... of which `plugin.getServer()` | 162 |
| Uses of the static `HomelandSecurity.instance()` | 30 |
| Files that import jspecify's `NonNull` | 36 |

No other repository in the organisation references `net.democracycraft.homelandSecurity.api`, and
the plugin publishes no artifact. So renaming the API's accessors breaks nothing that is known. It
is still a breaking change to the API, and the release that carries it is a major version.

## Four parts, in this order

Each part is its own stack and leaves the build green. The order matters: parts A and B are done by
tools and remove a third of the `plugin.getX()` calls, which makes part D smaller.

### Part A: accessors without `get`

**Rule.** A method the project declares, named `getX`, taking no arguments, becomes `x()`. This
covers `api/` and the plugin class's own 157 getters.

**What stays.**

- A method that implements or overrides one from outside the project keeps its name:
  `getHandlers()`, `getIdentifier()`, `getName()` where it is Bukkit's, and so on. The static
  `getHandlerList()` stays too, because Bukkit finds it by name.
- `isX()` stays. A boolean reads better as a question, and a record component named `closed` would
  already be `closed()`.
- `getX(argument)` stays. The playbook's rule is about getters, so that a class reads like a
  record. `getInvestigation(id)` is a lookup, not a getter. See Known limitations.
- `findX()` on the plugin class stays. It returns an `Optional` and the name says so.

**How.** The rename is done by a small program on the Java compiler's own tree API, which resolves
every call to the method it names. A text replace cannot tell `fight.getAttacks()` from
`event.getEntity()`. OpenRewrite was the first choice; the compiler's API does the same job with
nothing to download and no reformatting. The program lives in the scratchpad, not in the build.

1. It groups every getter with every same-named getter anywhere in one type's hierarchy. A group
   with a member declared outside the project is left alone, so an interface and its `Imp` move
   together and Bukkit's names stay.
2. It leaves a group alone when a type that sees it already has `x()`, or `x` is a keyword, and
   lists it.
3. It rewrites each declaration, call and method reference at its position, and nothing else.

**As built.** 1,110 declarations renamed over 605 files. 129 zero-argument getters remain:

- 78 are Bukkit's `getHandlers()` and `getHandlerList()`.
- 5 implement PlaceholderAPI or Essentials types. The program could not see those types, so it
  renamed them and the compiler refused; they were put back by hand.
- About 45 are on config records where `x()` is the raw value from the file and `getX()` applies a
  default or a floor. They are two different answers, so neither can take the other's name. Stage 3
  moves each default into the compact constructor, as CLAUDE.md already asks, and the getter goes.

Ten getters only repeated a record component (`CameraPose`, `CameraFrame`, `MarkerAnchor`, the
corpse location). They were renamed and the repeats deleted, with 39 record accessors that only
returned their own component.

**What could break without the compiler noticing.**

- A method found by name through reflection. The program in step 1 also lists every string
  constant in the bytecode that starts with `get` and names a project method, and each is read by
  hand.
- MyBatis reads a property of a bean parameter by its getter and, where there is none, straight
  from its field, so the rename cannot unbind a `#{...}` expression.
- The wiring tests name methods as strings (`initIntegrations`, `registerPlaceholders`). None is a
  getter; they are read to confirm it.

### Part B: logging

**Rule.** A class that logs takes a `java.util.logging.Logger` in its constructor. It is the
plugin's `getLogger()`. No `ComponentLogger`, no slf4j.

- `StyledLog` keeps its prefixes (`[Boot]`, `[Config]`, `[Jail]`) and its level setting, and takes a
  `Logger`. Its `Component` overloads are removed: each caller passes a string.
- A failure is `logger.log(Level.SEVERE, "what failed", exception)`.
- `HomelandDatabase`, the config loaders and the webhook sender take the same `Logger`.

**The one visible change.** Console lines lose their colour. `ComponentLogger` prints an Adventure
component with its colours; `java.util.logging` prints text. The words, the prefixes and the levels
are the same. This is what the playbook asks for, and it is the reason the rule exists: the
server's logger is the one operators read and filter.

### Part C: annotations and class shape

- **JetBrains annotations only.** The 36 files on jspecify's `NonNull` move to
  `org.jetbrains.annotations.NotNull`.
- **Every reference-typed parameter and return type is annotated.** A new rule in `ConventionTest`
  reads the bytecode of every project class and fails on one that is not. JetBrains annotations are
  kept in the class file, so ASM can see them. The test is written first; its first run is the list
  of what to fix. Where the right annotation is not obvious from the code, it is `@Nullable` only
  when a caller or the body shows null is possible, and `@NotNull` otherwise.
- **A class of static methods is `final` with a private constructor.** The same test fails on one
  that is not.
- **As built.** The rule is `SignatureConventionTest`. Its first run found 1,397 signatures.
  1,039 were components of config records and 41 were constructors the compiler writes. Of the
  rest, a program on the compiler's tree API annotated the ones the method body settles: a
  `return null` or a null check means `@Nullable`; a dereference, or a value handed to a `@NotNull`
  parameter, means `@NotNull`. 153 were read and decided by hand. Config types are exempt until
  stage 3, which decides for each key whether the file must carry it.
- **Synthetic and generated methods are skipped**: lambdas, bridge methods, record accessors and
  `equals`, enum `values` and `valueOf`.

### Part D: constructors take what they use

**Rule.** No static singleton, and no class takes the plugin unless it needs a `Plugin`: to
schedule a task, to make a `NamespacedKey`, or to register a listener. CLAUDE.md's Wiring table
already says which form each dependency takes. This part applies it to the code written before
that table.

1. **`HomelandSecurity.instance()` goes first.** 30 uses. Each caller is given what it reached
   for.
   As built: 16 of the 18 uses are gone, counted as `ConventionTest.noStaticPluginLookup` counts them
   (a whole-file match, so a call split over two lines counts). The two left are in `HomelandSecurityApi`
   and `DrivenItemDtoImp`, and the first only serves the second. `DrivenItemDtoImp`, a value type built from config,
   still resolves its Nexo item through the static. Handing it the service means changing how
   config value types are made, which is stage 3. A `ConventionTest` rule allows that one caller
   and fails on any other.
2. **Then one area at a time**, each its own pull request, smallest first: `service/` and
   `util/database`, the 55 listeners, the 33 command beans, the managers under `gameplay/`, and
   last the dialogs, which are about half of the 278.
   As built, outside the dialogs and commands: a program on the compiler's tree API converts a
   class when every use of the plugin in it is an accessor read, a method reference to one, or a
   use as a Bukkit `Plugin`. Each accessor becomes a `Supplier` parameter and field, each read
   becomes `x.get()` in the same place, and every call site passes `plugin::x`. It runs in rounds:
   converting a class frees the classes that only handed it the plugin. Eleven rounds converted
   147 fields, constructors and static methods. A `Supplier` is used even for a manager built
   early, because it keeps each read where it was; narrowing those to the plain interface is a
   follow-up that can be done class by class.

   Left after it: 29 classes that open a dialog or hand the plugin to themselves (the tools, the
   crime scene, the brushable adapters), then the 37 command classes, which stage 5 rewrites, and
   the 94 dialog classes.
3. **A class is given the interface, never a bag.** No `Services` or `Context` record that carries
   every manager: that is the plugin object under another name, and a test would still have to
   build all of it. Where a screen needs six things it takes six. Where that reads badly, the
   screen is doing too much and that is recorded as a follow-up, not hidden behind a holder.
4. **The plugin class keeps its fields and loses the getters nothing calls any more.** It stays the
   one place that builds everything.
5. **The plugin class's long methods are split, each its own task.** `registerConfigs()` is about
   700 lines of separate `registerTransform(...)` calls and splits by area with no shared state.
   `lateInit()` splits into its boot steps. `registerListeners()` and `onEnable()` follow if they
   are still long.

The dialogs get their own short spec before they start. They share an engine, a navigator and a
style, and the right seam for those is easier to see once the other areas are done.

## Conventions that apply

- `code-style`: accessors, nullability, class shape, logging, wiring.
- `testing`: seams. A class that takes an interface can be built with a fake.
- `threading`: a class takes its executor. Classes that call `Bukkit.getScheduler()` themselves are
  fixed in part D as they are reached.
- `release`: the API rename is a breaking change.

## Error handling

Parts A and C change names and annotations and cannot fail at runtime, except through reflection,
which part A checks by hand.

Part B changes where a failure is written, not whether. Every `catch` that logs today still logs,
at the same level, with the exception attached.

Part D can fail at boot: a dependency built later than its consumer throws
`IllegalStateException("... is not initialized yet.")` when it is resolved eagerly. The rule from
CLAUDE.md holds: such a dependency is injected as a `Supplier`. Each area's pull request is booted
on `runServer` against an empty database before it is committed.

## Testing

- The baseline is 2,321 tests, 0 failed, 1 skipped, 191 result files. Each part ends at that count
  plus what it adds.
- Part A adds no test. The compiler and the existing suite are the check.
- Part B adds a test for `StyledLog`: the prefix and the level reach a recording `Handler`.
- Part C adds two `ConventionTest` rules, written before the fixes.
- Part D adds, per area, a test that builds one class of that area with fakes and no plugin. It is
  the proof the seam exists.
- `DialogWiringTest`, `SoftDependencyLoadingTest` and `ConventionTest` read bytecode and name
  methods. They are run after every part, and any name they hold is updated in the same commit.

## Known limitations

- **Lookups keep `get`.** The 301 `getX(argument)` methods are not renamed. Dropping `get` from
  `getInvestigation(id)` gives `investigation(id)`, which reads as an accessor and is not one. If
  they should go too, that is one more run of the same tool.
- **`Imp`, `Dto` and `Manager` names stay.** The playbook's naming rule lists `XCommand`,
  `XListener`, `XEntity` and `XSettings`. It does not rule on an implementation suffix. `Row`
  becomes `Entity` in stage 6 and `Config` becomes `Settings` in stage 3, with the code they name.
- **Console colour is lost**, as said under Logging.
- **Part D is long.** 278 files, by hand. It is split so that each area can ship alone, and the
  later stages do not wait for the dialogs: stages 3 to 7 can start once the area they touch is
  done.
- **Packages are untouched.** Stage 8 moves every file once.
