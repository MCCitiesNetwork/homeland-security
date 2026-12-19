# Playbook alignment, stage 1: build and style

## Goal

Bring the build, the import rules and CI in line with the paper-plugin-playbook, and make the build
enforce them. Nothing a player or an operator can see changes.

This is the first of eight stages. It goes first because it adds Checkstyle to `check`, so no later
stage can drift back.

## The eight stages

Each stage gets its own spec and plan. The six rules the project had set aside on purpose are now in
scope, and each sits in the stage that owns it. They are marked "was an exception".

| # | Stage | What it covers |
|---|---|---|
| 1 | Build and style | This spec. |
| 2 | Wiring and class shape | The 4,071-line plugin class and the 278 files that take it whole. 1,448 `getX()` accessors. `java.util.logging.Logger` in place of `ComponentLogger` and `StyledLog`. Naming. |
| 3 | Configuration | `AtomicReference<XSettings>` in place of `Supplier<XConfig>`. `@Required`. Stop inserting keys into the operator's file and warn instead (was an exception). |
| 4 | Localisation | `MessageContainer` and `MessageKeys` in place of `Messages`. The 152 `Component.text("...")` literals. |
| 5 | Commands | Brigadier in place of Cloud (was an exception). `homelandsecurity.command.*` permission nodes (was an exception). Sealed outcomes. |
| 6 | Database | Neutral and vendor mapper pairs. Text-block SQL. `XEntity` with `@ConstructorArgs` (was an exception). PascalCase tables and camelCase columns (was an exception). A namespaced version table. Testcontainers on MariaDB that fails without Docker. |
| 7 | Currency | `double` and `DOUBLE` in place of `long` cents (was an exception). `EconomyProvider` and a sealed `PaymentResult`. |
| 8 | Packages, modules, release | The base package renamed to `com.minecraftcitiesnetwork.homelandsecurity`. Packages by feature. `api`, `core` and `platform:paper-plugin`. The publish convention and `deploy.yml`. Version 2.0.0. |

Three things to settle when their stage is designed, noted here so they are not lost:

- **Stage 5.** One command uses a Cloud flag. The playbook allows Cloud for a command with flags, so
  that command is either kept on Cloud or its flag becomes a literal.
- **Stage 6.** The table rename runs against a production database with about 14,600 cases. It needs
  a migration that can run unattended, tested on a restored dump first.
- **Stage 7.** The playbook marks the `double` rule as under review and says not to half-adopt a
  change. The debt ledger's never-twice rule depends on exact amounts, so that stage must show how
  it holds with `double`.

Stages 5, 6 and 7 each need operator action, so the release that carries them is a major version.

## What stage 1 changes

### The build

| Today | After |
|---|---|
| Every version is a literal in `build.gradle.kts` | Every version is in `gradle/libs.versions.toml`. No version literal in any build script. |
| `version = "1.1.0"` in `build.gradle.kts` | `version=1.1.0` in `gradle.properties`, which Gradle reads itself. The number does not change in this stage. |
| No `buildSrc` | `buildSrc` with two convention plugins: `homelandsecurity-conventions` and `homelandsecurity-shared-relocation`. |
| The Kotlin plugin is applied, with no Kotlin sources | Removed. |
| `org.jetbrains:annotations` is `implementation` | `compileOnly`. The version does not change. |
| Relocations are inline, under `...homelandSecurity.libs` | They are in `homelandsecurity-shared-relocation`, under `net.democracycraft.homelandSecurity.libraries` (renamed before 2.0.0 to `com.minecraftcitiesnetwork.homelandsecurity.libraries`). |
| plugin-infrastructure is shaded but not relocated | Relocated with the others. |

`homelandsecurity-conventions` sets the group, the Java 25 toolchain, `options.release`,
UTF-8, JUnit 5 and Checkstyle. It reads the catalog by name, because a
precompiled script plugin cannot use the generated `libs` accessors.

`build.gradle.kts` keeps what is this project's own: its repositories and their content filters, its
dependencies, `stageGameConfig`, `acceptEula`, `runServer` and its downloaded plugins, the
`-Xlint:all` arguments, and the Docker socket and API version settings on `test`. The one-line
comments on workarounds stay with the lines they explain.

Two effects on the jar, both wanted:

- **The Kotlin standard library leaves it.** The Kotlin plugin adds `kotlin-stdlib` as a dependency,
  so the shaded jar carries a whole unrelocated `kotlin/` tree today. Any other plugin on the server
  that also bundles Kotlin shares that package with it.
- **plugin-infrastructure moves under the plugin's own package.** It is the network's shared
  library, so another plugin on the server can bundle a different version of it. Unrelocated, the
  two share one package.

The relocation prefix keeps the base package's spelling, `homelandSecurity`. Stage 8 renamed the
package, and the prefix with it: the libraries are under
`com.minecraftcitiesnetwork.homelandsecurity.libraries` now.

### Checkstyle and `.editorconfig`

`config/checkstyle/checkstyle.xml` and `.editorconfig` are the playbook's files, unchanged.
Checkstyle is 14.4.0, the current release. It runs in `check`, so `./gradlew build` fails on:

- a wildcard import;
- a static import;
- an unused import;
- `printStackTrace(`;
- `System.out.` or `System.err.`.

There is no `suppressions.xml`. Nothing in this stage needs one.

`.gitattributes` is added as the playbook has it. No tracked file has CRLF line endings, so it
rewrites nothing.

### The source changes Checkstyle forces

All of these change how a name is written and nothing else.

| What | Size | Change |
|---|---|---|
| Wildcard imports, main | 36 files; 29 of them are `java.util.*` | Each becomes the explicit imports the file uses. |
| Wildcard import, test | 1 file, `Mockito.*` | Covered by the row below. |
| Static imports, main | 2 files, each one parser factory | `ConfigNameParser.configNameParser()`, `InvestigationParser.investigationParser()`. |
| Static imports, test | 185 of 195 files | Every call is qualified: `Assertions.assertThat(...)`, `Mockito.mock(...)`, `Players.steve()`, `Times.T0`. Over 4,000 call sites. |
| `System.out` in tests | 5 lines in `ShotIntentLoadTest` | The harness reports its timings through a `java.util.logging.Logger`. |
| Unused imports | Not known until Checkstyle runs | Removed. |

The test rewrite is done by a script, not by hand. For each file it reads the static imports,
qualifies each bare use of an imported name, and replaces the static import with a plain one. It
lives in the scratchpad and is not committed. No test uses JUnit's `Assertions`, so AssertJ's
`Assertions` is the only class of that name and there is no clash to resolve.

### Final listeners

Listener classes that are not `final` become `public final class`, except
`AbstractMovementListener`, which two packetevents listeners extend and which stays abstract.

### CI

`.github/workflows/gradle.yml` becomes `.github/workflows/build.yml`, following the playbook's
reference:

- runs on a push to `master`, on every pull request, and on manual dispatch;
- a concurrency group with `cancel-in-progress: true`;
- `permissions: contents: read`;
- JDK 25, which is what the toolchain names;
- `./gradlew build`, so the tests and Checkstyle run;
- uploads the jar, kept 14 days, leaving out the `-unshaded` jar.

Two things in today's workflow that the reference lacks are kept: the test report uploaded when a
build fails, and the dependency-submission job.

There is no `deploy.yml` yet. Nothing publishes until stage 8 gives the project an `api` module, and
the Maven repository URL is asked for then.

## Conventions that apply

- `project-setup`: the convention plugins, the catalog, `gradle.properties`, relocation, Checkstyle.
- `code-style`: imports, final listeners, no `System.out`.
- `testing`: qualified assertions.
- `release`: `build.yml`. Versioning and `deploy.yml` are stage 8.

## Error handling

There is no runtime code in this stage, so nothing new can fail on a server. The one runtime risk is
relocation: a class named by a string, or a service file, that still points at the old package.

- `mergeServiceFiles()` stays, so MyBatis and Cloud service files are rewritten with the classes.
- The shaded jar is inspected on every build, by the `checkShadedJar` task beside the relocation
  list: the class `paper-plugin.yml` names as main is there, every class is under
  `com/minecraftcitiesnetwork/homelandsecurity/`, each listed library is under its `libraries/`
  folder, and `IntegrationResolver` still holds the name it looks Namebook up by.
- `./gradlew runServer` boots the jar and the log is read for a `NoClassDefFoundError` or a
  `ClassNotFoundException`. This is a manual check.

## Testing

- Record the test counts before anything changes: passed, failed and skipped.
- After each task, `./gradlew build` must pass with `checkstyleMain`, `checkstyleTest` and `test`
  executed, and the counts must equal the baseline. A count that drops means the import rewrite
  broke test discovery.
- A new `PluginDescriptorTest`, as the playbook has it: `paper-plugin.yml` names the main class and
  has its version expanded. It guards the move of the version into `gradle.properties`.
- The existing wiring tests cover the rest. `DialogWiringTest`, `ConventionTest` and
  `SoftDependencyLoadingTest` read bytecode, which the import changes do not alter.

## Order of work

Each step is one commit and leaves the build green.

1. Catalog, `gradle.properties`, `buildSrc` and the two conventions; drop Kotlin; move annotations
   to `compileOnly`; `PluginDescriptorTest`. Checkstyle is configured but its tasks do not fail the
   build yet (`isIgnoreFailures = true`).
2. Relocate under `.libraries`, with plugin-infrastructure. Inspect the jar and boot the server.
3. Fix imports in main: wildcards, the two static imports, unused imports.
4. Fix imports in tests, and `ShotIntentLoadTest`'s output.
5. Remove `isIgnoreFailures`. Checkstyle now fails the build.
6. Make the listeners final.
7. Replace `gradle.yml` with `build.yml`.
8. Update `CLAUDE.md`: the build section, the new rules, and the file counts, which say about 620
   source files where there are 1,079.

It ships as one stack, made with `gh stack`.

## Known limitations

- **Annotations and naming are not checked.** Checkstyle covers imports and output calls only. The
  36 files that import jspecify's `NonNull` are left for stage 2, which touches every signature
  anyway.
- **The database tests still run MySQL and still skip without Docker.** That, and the bare
  `schema_version` table, moved to stage 6, where the rest of the database work is. A version table
  rename has to carry production's recorded version across, and it should not ride in a stage that
  promises no runtime change.
- **The base package is still `homelandSecurity`.** Renaming it moves every file, so it waited for
  stage 8. Stage 8 renamed it to `com.minecraftcitiesnetwork.homelandsecurity`, as a whole-tree move
  of its own on the api module's branch, before the move into feature packages: every file moved
  twice in stage 8, not once.
- **The version stays 1.1.0.** Opening `2.0.0-SNAPSHOT` belongs with the first stage that needs
  operator action.
- **The `Imp` suffix, `Dto` and `Row` names are untouched.** Stage 2 and stage 6.
