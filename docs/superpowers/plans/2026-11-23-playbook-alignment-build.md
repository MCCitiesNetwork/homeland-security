# Playbook alignment, stage 1: build and style - implementation plan

**Goal:** the build, imports and CI follow the paper-plugin-playbook, and `./gradlew build` enforces it.
**Spec:** `docs/superpowers/specs/2026-11-23-playbook-alignment-build-design.md`

**Baseline, recorded 2026-11-23 on `master` at `406f8a1c` with Docker running:** 2,320 tests,
0 failures, 0 errors, 1 skipped, 190 result files. Every task ends with these same counts, plus
whatever the task adds.

**How each task is checked.** This stage adds almost no behaviour, so the failing check is mostly
Checkstyle itself: a task's rule is switched on, seen to fail on the code as it stands, then the
code is fixed. Count results with:

```
python3 -c "import glob,xml.etree.ElementTree as E;r=[E.parse(p).getroot() for p in glob.glob('build/test-results/test/*.xml')];print(sum(int(x.get('tests')) for x in r),sum(int(x.get('failures'))+int(x.get('errors')) for x in r),sum(int(x.get('skipped')) for x in r),len(r))"
```

**The stack.** Four branches, made with `gh stack`, each passing `./gradlew build` on its own:

| Branch | Tasks |
|---|---|
| `playbook/1-build-conventions` | 1, 2 |
| `playbook/2-explicit-imports` | 3, 4, 5 |
| `playbook/3-final-listeners` | 6 |
| `playbook/4-build-workflow` | 7, 8 |

Commit subjects follow this project's style (a short imperative sentence), not Conventional Commits.

Every `./gradlew build` ticked below was run on macOS, with Docker running. None was run on Windows.

## Task 1: Catalog, `gradle.properties` and the conventions plugin

**Files:** create `gradle/libs.versions.toml`, `buildSrc/settings.gradle.kts`,
`buildSrc/build.gradle.kts`, `buildSrc/src/main/kotlin/homelandsecurity-conventions.gradle.kts`,
`config/checkstyle/checkstyle.xml`, `.editorconfig`, `.gitattributes`,
`src/test/java/net/democracycraft/homelandSecurity/PluginDescriptorTest.java`; modify
`build.gradle.kts`, `gradle.properties`.

- [x] Write `PluginDescriptorTest`: `paper-plugin.yml` on the classpath contains
      `main: net.democracycraft.homelandSecurity.HomelandSecurity` and no `${`. Qualified AssertJ
      `Assertions`. It passes today; it is the guard for moving the version, so prove it by
      breaking the `expand` once and seeing it fail.
- [x] `gradle.properties`: add `version=1.1.0`.
- [x] `gradle/libs.versions.toml`: every version now in `build.gradle.kts`, unchanged, plus
      `java = "25"`, `minecraft = "26.3"` and `checkstyle = "14.4.0"`.
- [x] `buildSrc` as the playbook's single-project template has it, with Shadow on its classpath.
- [x] `homelandsecurity-conventions`: group `net.democracycraft`, toolchain,
      `options.release`, UTF-8, JUnit platform, Checkstyle
      with `isIgnoreFailures = true` until task 5.
- [x] `build.gradle.kts`: apply `java-library`, the convention, Shadow without a version and
      run-paper by alias; remove `kotlin("jvm")` and the `kotlin {}` block; every dependency through
      `libs`; annotations `compileOnly`; `runServer` at `libs.versions.minecraft`.
- [x] Copy `checkstyle.xml`, `.editorconfig` and `.gitattributes` from the playbook, then adapt them (the inline-name rule, the line limit, the YAML indent).
- [x] Run `./gradlew build`. Expect success, `checkstyleMain` and `checkstyleTest` executed with
      warnings, 2,321 tests.
- [x] `unzip -l build/libs/HomelandSecurity-1.1.0.jar | grep -c ' kotlin/'` prints 0.
- [x] Commit: `Move the build onto a version catalog and a conventions plugin`.

## Task 2: Relocate in one place, plugin-infrastructure included

**Files:** create `buildSrc/src/main/kotlin/homelandsecurity-shared-relocation.gradle.kts`; modify
`build.gradle.kts`.

- [x] The convention relocates `org.incendo.cloud`, `org.spongepowered.configurate`,
      `io.leangen.geantyref`, `org.apache.ibatis`, `de.bsommerfeld.pathetic` and
      `com.minecraftcitiesnetwork.pluginInfrastructure` under
      `net.democracycraft.homelandSecurity.libraries`.
- [x] Remove every `relocate` line from `build.gradle.kts`; keep `mergeServiceFiles()` and the
      `net.kyori` exclusion.
- [x] Run `./gradlew build`; 2,321 tests.
- [x] List the jar: no entry under `kotlin/`, `com/minecraftcitiesnetwork/`, `org/incendo/`,
      `org/apache/ibatis/` or `net/democracycraft/homelandSecurity/libs/`.
- [x] `./gradlew runServer`, wait for `Done`, stop it. Read the log for `NoClassDefFoundError`,
      `ClassNotFoundException` and any HomelandSecurity stack trace. Manual check; report it as such.
- [x] Commit: `Relocate every bundled library from one place, plugin-infrastructure included`.

## Task 3: Explicit imports in main

**Files:** modify the 36 main files with a wildcard import, `ConfigAdminCommand.java`,
`InvestigationAdminCommand.java`, and every main file Checkstyle reports for an unused import.

- [x] Run `./gradlew checkstyleMain` and save the report: this is the failing list.
- [x] Replace each wildcard with the imports the file uses. Remove a wildcard, compile, and add
      what the compiler names.
- [x] Qualify the two parser factories and drop their static imports.
- [x] Remove unused imports.
- [x] `./gradlew checkstyleMain` reports nothing; `./gradlew build` passes; 2,321 tests.
- [x] Commit: `Import every type by name in the plugin's sources`.

## Task 4: Qualified calls in tests

**Files:** modify the 185 test files with a static import and `ShotIntentLoadTest.java`.

- [x] Run `./gradlew checkstyleTest` and save the report.
- [x] Write the rewrite script in the scratchpad. Per file: read each `import static X.Y.member;`
      (and `.*`), qualify every bare use of the member as `Y.member`, replace the static import with
      `import X.Y;`, and skip a use already qualified or declared in the file.
- [x] Run it, then `./gradlew compileTestJava`; fix what the compiler names by hand.
- [x] `ShotIntentLoadTest`: report through a `java.util.logging.Logger`.
- [x] `./gradlew checkstyleTest` reports nothing; `./gradlew build` passes; 2,321 tests, 191 result
      files. A lower count means discovery broke.
- [x] Commit: `Say where every assertion and fixture in a test comes from`.

## Task 5: Checkstyle fails the build

**Files:** modify `buildSrc/src/main/kotlin/homelandsecurity-conventions.gradle.kts`.

- [x] Remove `isIgnoreFailures`.
- [x] Add `import java.util.*;` to one main file; `./gradlew build` fails on it. Revert.
- [x] `./gradlew build` passes.
- [x] Commit: `Fail the build on a wildcard, static or unused import`.

## Task 6: Final listeners

**Files:** modify the 49 non-final classes that implement `Listener`.

- [x] List them: `grep -rhE 'class \w+.* implements .*\bListener' src/main/java | grep -v final`.
- [x] Add `final` to each. A class a test mocks stays mockable: Mockito 5's inline maker mocks
      final classes.
- [x] `./gradlew build` passes; 2,321 tests.
- [x] Commit: `Make every listener final`.

## Task 7: The build workflow

**Files:** create `.github/workflows/build.yml`; delete `.github/workflows/gradle.yml`.

- [x] Write `build.yml` from the playbook's reference: push to `master`, pull requests, manual
      dispatch, the concurrency group, JDK 25, `./gradlew build`, jars kept 14 days without
      `-unshaded`. Keep the failed-build test report and the dependency-submission job.
- [ ] It can only be verified on GitHub: the run on the stack's pull request is the check.
      Pending: Actions is disabled on the repository, so neither leg has run.
- [x] Commit: `Build pull requests with the playbook's workflow`.

## Task 8: CLAUDE.md

**Files:** modify `CLAUDE.md`, `TESTING.md` where it names a changed command.

- [x] Build section: the catalog, `buildSrc`, where the version lives, Checkstyle in `check`.
- [x] Imports section: no static imports, tests included; the relocation prefix and convention.
- [x] Dependencies section: plugin-infrastructure is relocated.
- [x] The file counts: 1,079 source files and 196 test files.
- [x] A short "Playbook alignment" section naming the eight stages and which are done.
- [x] `./gradlew build` passes.
- [x] Commit: `Describe the build as it now is`.
