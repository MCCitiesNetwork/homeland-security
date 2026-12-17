package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import java.security.MessageDigest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.SqlScripts;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandSecuritySchemaMigrator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks the migration list is internally consistent.
 * <p>
 * None of this needs a database. It catches the ways a migration list rots: a step naming a file
 * that was never written, two steps claiming the same version, a version inserted below one that
 * production has already recorded and which therefore will never run, or a migration aimed at a
 * table that does not exist.
 */
class MigrationsTest {

    private static final Path MIGRATIONS = Modules.mainResource(HomelandSecuritySchemaMigrator.MIGRATIONS.toString());
    private static final Path CHECKSUMS = Modules.plugin().resolve("src/test/resources/schema/migration-checksums.txt");

    @Test
    @DisplayName("every migration step has its SQL file")
    void everyStepHasItsFile() {
        List<String> missing = new ArrayList<>();
        for (MigrationStep step : HomelandSecuritySchemaMigrator.STEPS) {
            if (!Files.exists(MIGRATIONS.resolve(step.resourcePath()))) {
                missing.add(step.resourcePath());
            }
        }

        Assertions.assertThat(missing)
                .as("a step whose file is missing throws at boot, and the boot is what applies the "
                        + "schema, so the plugin will not start")
                .isEmpty();
    }

    @Test
    @DisplayName("a migration that has already shipped is never edited in place")
    void releasedMigrationsAreNeverEdited() throws Exception {
        Map<String, String> baseline = checksums(false);

        Map<String, String> changed = new TreeMap<>();
        List<String> unlisted = new ArrayList<>();
        for (Path file : migrationFiles()) {
            String name = file.getFileName().toString();
            String actual = sha256(Files.readAllBytes(file));
            String expected = baseline.remove(name);
            if (expected == null) {
                unlisted.add(name + "  " + actual);
            } else if (!expected.equals(actual)) {
                changed.put(name, actual);
            }
        }

        Assertions.assertThat(changed)
                .as("a migration runs once and its version is recorded. Editing it afterwards "
                        + "changes what a fresh database gets and nothing whatsoever for one that "
                        + "already passed that version, so the fix reaches new servers and leaves "
                        + "production exactly as it was - which is what happened to V2. Add a new "
                        + "version instead. Listed here are the files and their new checksums.")
                .isEmpty();

        Assertions.assertThat(unlisted)
                .as("a new migration needs a line in " + CHECKSUMS + " so that editing it later is "
                        + "caught. Add the lines printed here.")
                .isEmpty();

        Assertions.assertThat(baseline.keySet())
                .as("these are listed as released migrations but the files are gone; a database "
                        + "part-way through the list can no longer be brought up to date")
                .isEmpty();
    }

    @Test
    @DisplayName("the tables from before V10 that the rename is tested against are never edited")
    void theTablesBeforeTheRenameAreNeverEdited() throws Exception {
        assertFixtureUnchanged(SqlScripts.TABLES_BEFORE_V10);
    }

    @Test
    @DisplayName("the dump of production's tables that the rename is tested against is never edited")
    void theProductionTablesBeforeTheRenameAreNeverEdited() throws Exception {
        assertFixtureUnchanged(SqlScripts.TABLES_PRODUCTION_BEFORE_V10);
    }

    private static void assertFixtureUnchanged(Path fixture) throws Exception {
        String name = fixture.getFileName().toString();
        Assertions.assertThat(sha256(Files.readAllBytes(fixture)))
                .as(name + " is a database V10 is proved against. Edited, the proof moves with it. "
                        + "Its checksum is the fixture line in " + CHECKSUMS)
                .isEqualTo(checksums(true).get(name));
    }

    /** The lines of the checksum file: the migrations, or with {@code fixtures} the test fixtures. */
    private static Map<String, String> checksums(boolean fixtures) throws Exception {
        Map<String, String> checksums = new TreeMap<>();
        for (String line : Files.readAllLines(CHECKSUMS)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            List<String> parts = List.of(line.trim().split("\\s+"));
            boolean fixture = parts.getFirst().equals("fixture");
            if (fixture == fixtures) {
                List<String> named = fixture ? parts.subList(1, parts.size()) : parts;
                checksums.put(named.get(0), named.get(1));
            }
        }
        return checksums;
    }

    private static String sha256(byte[] bytes) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    /** Where a table name can appear in these files, as opposed to a column name. */
    private static final Pattern TABLE_IN_STATEMENT = Pattern.compile(
            "(?:ALTER\\s+TABLE|INSERT\\s+INTO|DELETE\\s+FROM|UPDATE|CREATE\\s+TABLE(?:\\s+IF\\s+NOT\\s+EXISTS)?|FROM|JOIN)\\s+`([^`]+)`",
            Pattern.CASE_INSENSITIVE);

    /** The guarded form: a name compared against information_schema rather than used directly. */
    private static final Pattern TABLE_IN_GUARD = Pattern.compile(
            "TABLE_NAME\\s*=\\s*'([^']+)'", Pattern.CASE_INSENSITIVE);

    /** Both names of a rename. */
    private static final Pattern TABLE_RENAMED = Pattern.compile(
            "RENAME\\s+TABLE\\s+`([^`]+)`\\s+TO\\s+`([^`]+)`", Pattern.CASE_INSENSITIVE);

    /** The step that renamed every table: the names before it and after it are different sets. */
    private static final int RENAME_VERSION = HomelandSecuritySchemaMigrator.RENAME_VERSION;

    /**
     * Both starting points V10 is proved against: the shipped DDL at version 9, and production's own
     * tables dumped schema-only. The Docker-free checks read both, so the one that only
     * {@code SchemaRenameIT} (which needs Docker) builds is held to them as well.
     */
    private static final List<Path> TABLES_BEFORE_RENAME_FIXTURES =
            List.of(SqlScripts.TABLES_BEFORE_V10, SqlScripts.TABLES_PRODUCTION_BEFORE_V10);

    /** The version table, renamed in Java by the migrator and not by V10's SQL. */
    private static final String OLD_VERSION_TABLE = "schema_version";

    private static int versionOf(Path file) {
        String name = file.getFileName().toString();
        return Integer.parseInt(name.substring(1, name.indexOf("__")));
    }

    private static final Pattern TABLE_CREATED = Pattern.compile(
            "CREATE\\s+TABLE(?:\\s+IF\\s+NOT\\s+EXISTS)?\\s+`([^`]+)`", Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("every table a migration names is a table that exists")
    void everyTableAMigrationNamesExists() throws Exception {
        // V10 renamed every table, so which names exist depends on when a step runs: the old ones
        // up to V9, both for V10 itself, the new ones after it. V10's renames are held apart below.
        Set<String> before = tablesBeforeTheRename();
        Set<String> after = tablesAfterTheRename();

        Map<String, Set<String>> unknown = new TreeMap<>();
        for (Path file : migrationFiles()) {
            String sql = Files.readString(file);
            int version = versionOf(file);
            Set<String> named = new LinkedHashSet<>();
            collect(TABLE_IN_STATEMENT, sql, named);
            collect(TABLE_IN_GUARD, sql, named);
            if (version != RENAME_VERSION) {
                named.addAll(bothNamesOfEachRename(sql));
            }
            if (version <= RENAME_VERSION) {
                named.removeAll(before);
            }
            if (version >= RENAME_VERSION) {
                named.removeAll(after);
            }
            if (!named.isEmpty()) {
                unknown.put(file.getFileName().toString(), named);
            }
        }

        Assertions.assertThat(unknown)
                .as("a migration aimed at a table that does not exist matches nothing and reports "
                        + "nothing: it is a no-op that looks applied, because the migrator records "
                        + "the version either way. V2 named murder_investigations while the table "
                        + "is murder-investigations, so the typo it was written to correct survived "
                        + "in production - and its own test passed, because the test created the "
                        + "wrong name too. A test can only tell you the migration agrees with "
                        + "itself; this is what tells you it agrees with the schema.")
                .isEmpty();
    }

    @Test
    @DisplayName("V10 renames every old table, from an old name to a new one")
    void theRenameTakesEveryOldNameToANewOne() throws Exception {
        Path file = MIGRATIONS.resolve(HomelandSecuritySchemaMigrator.STEPS.stream()
                .filter(step -> step.version() == RENAME_VERSION)
                .findFirst()
                .orElseThrow()
                .resourcePath());
        Set<String> before = tablesBeforeTheRename();
        Set<String> after = tablesAfterTheRename();
        after.remove(HomelandSecuritySchemaMigrator.VERSION_TABLE);

        List<String> wrong = new ArrayList<>();
        List<String> from = new ArrayList<>();
        List<String> to = new ArrayList<>();
        Map<String, String> pairs = new TreeMap<>();
        Matcher renames = TABLE_RENAMED.matcher(Files.readString(file));
        while (renames.find()) {
            if (!before.contains(renames.group(1)) || !after.contains(renames.group(2))) {
                wrong.add(renames.group(1) + " to " + renames.group(2));
            }
            from.add(renames.group(1));
            to.add(renames.group(2));
            pairs.put(renames.group(1), renames.group(2));
        }

        Assertions.assertThat(wrong)
                .as("each rename takes a name from before V10 to a name the shipped tables use. Accepting "
                        + "either set for both sides let a rename aimed at the wrong table pass")
                .isEmpty();
        Assertions.assertThat(from)
                .as("every table from before V10 is renamed once, or a database keeps one the code no longer reads")
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(before);
        Assertions.assertThat(to)
                .as("every table the code reads is the target of one rename")
                .doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(after);
        Assertions.assertThat(pairs)
                .as("each old table becomes the new table with its columns, so two swapped targets fail")
                .isEqualTo(expectedRenames());
    }

    private static final Pattern TABLE_WITH_COLUMNS = Pattern.compile(
            "CREATE\\s+TABLE(?:\\s+IF\\s+NOT\\s+EXISTS)?\\s+`([^`]+)`\\s*\\((.*?)\\n\\)\\s*ENGINE", Pattern.DOTALL);
    private static final Pattern COLUMN = Pattern.compile("^\\s*`([^`]+)`", Pattern.MULTILINE);

    /**
     * Which old table becomes which new one, worked out from the two schemas rather than written out
     * again: V10 changed nothing but names, so an old table's columns in camelCase are the new
     * table's columns, in order. The table V3 made has the same columns as {@code jail_inventory}, so
     * it cannot be told apart this way and is named. A column a later step added is left out of the
     * shipped table, as {@link #ADDED_AFTER_V10} lists it, and one it put in place of another is read
     * as the one it replaced ({@link #REPLACED_AFTER_V10}).
     */
    private static Map<String, String> expectedRenames() throws Exception {
        Map<List<String>, String> newByColumns = new HashMap<>();
        TABLE_WITH_COLUMNS.matcher(Files.readString(Modules.mainResource("schema/tables.sql"))).results()
                .forEach(table -> Assertions.assertThat(newByColumns.put(columnsBeforeLaterSteps(table.group(1), table.group(2)), table.group(1)))
                        .as("two shipped tables with the same columns cannot be told apart").isNull());
        Map<Path, Map<String, String>> renamesByFixture = new LinkedHashMap<>();
        for (Path fixture : TABLES_BEFORE_RENAME_FIXTURES) {
            renamesByFixture.put(fixture, renamesIn(fixture, newByColumns));
        }
        Map<String, String> expected = renamesByFixture.values().iterator().next();
        renamesByFixture.forEach((fixture, renames) -> Assertions.assertThat(renames)
                .as("%s and the first fixture agree on what each table becomes", fixture.getFileName())
                .isEqualTo(expected));
        expected.put("jail_inventory_orphaned", "JailInventoryOrphaned");
        Assertions.assertThat(expected).as("every old table has a new one with its columns").doesNotContainValue(null);
        return expected;
    }

    /** What each old table in one fixture becomes, by its columns, apart from the two named in the caller. */
    private static Map<String, String> renamesIn(Path fixture, Map<List<String>, String> newByColumns) throws Exception {
        Map<String, String> renames = new TreeMap<>();
        TABLE_WITH_COLUMNS.matcher(Files.readString(fixture)).results()
                .filter(table -> !table.group(1).equals("jail_inventory_orphaned"))
                .filter(table -> !table.group(1).equals(OLD_VERSION_TABLE))
                .forEach(table -> renames.put(table.group(1), newByColumns.get(columnsOf(table.group(2)).stream()
                        .map(MigrationsTest::camelCase).toList())));
        return renames;
    }

    /** Columns a step after V10 added to a shipped table, by table: V12's and V14's. */
    private static final Map<String, List<String>> ADDED_AFTER_V10 = Map.of("Attack", List.of("attackerLife", "victimSideLife"),
            "StepInNotice", List.of("attackerLife", "victimLife", "bystanderLife"),
            "WantedLevelHistory", List.of("judgedStepInGraceMs"), "RecordVoidCharge", List.of("judgedStepInGraceMs"));

    /** Columns a step after V10 put in place of another, by table, each named as it was before: V13's. */
    private static final Map<String, Map<String, String>> REPLACED_AFTER_V10 = Map.of("Attack", Map.of("lawfulness", "lawful"));

    private static List<String> columnsBeforeLaterSteps(String table, String body) {
        List<String> added = ADDED_AFTER_V10.getOrDefault(table, List.of());
        Map<String, String> replaced = REPLACED_AFTER_V10.getOrDefault(table, Map.of());
        return columnsOf(body).stream()
                .filter(column -> !added.contains(column))
                .map(column -> replaced.getOrDefault(column, column))
                .toList();
    }

    private static List<String> columnsOf(String body) {
        return COLUMN.matcher(body).results().map(column -> column.group(1)).toList();
    }

    private static String camelCase(String snake) {
        String[] words = snake.split("_");
        return words[0] + Arrays.stream(words).skip(1)
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining());
    }

    private static List<String> bothNamesOfEachRename(String sql) {
        return TABLE_RENAMED.matcher(sql).results()
                .flatMap(rename -> Stream.of(rename.group(1), rename.group(2)))
                .toList();
    }

    /** The tables up to V9: the shipped tables then, and what the migrations made themselves. */
    private static Set<String> tablesBeforeTheRename() throws Exception {
        Set<String> before = new TreeSet<>();
        for (Path fixture : TABLES_BEFORE_RENAME_FIXTURES) {
            collect(TABLE_CREATED, Files.readString(fixture), before);
        }
        before.remove(OLD_VERSION_TABLE);
        before.addAll(tablesTheMigrationsCreateThemselves());
        return before;
    }

    /** The tables from V10 on. */
    private static Set<String> tablesAfterTheRename() throws Exception {
        Set<String> after = new TreeSet<>(SchemaSnapshotTest.createdTables());
        after.add("JailInventoryOrphaned"); // V3's own table, under the name V10 gave it
        after.add(HomelandSecuritySchemaMigrator.VERSION_TABLE); // the migrator's own bookkeeping, created before any step runs
        return after;
    }

    /** A migration may make a table of its own - somewhere to park rows a change displaces. */
    private static Set<String> tablesTheMigrationsCreateThemselves() throws Exception {
        Set<String> created = new TreeSet<>();
        for (Path file : migrationFiles()) {
            collect(TABLE_CREATED, Files.readString(file), created);
        }
        return created;
    }

    private static List<Path> migrationFiles() throws Exception {
        try (var walk = Files.list(MIGRATIONS)) {
            return walk.filter(path -> path.getFileName().toString().endsWith(".sql")).sorted().toList();
        }
    }

    private static void collect(Pattern pattern, String sql, Set<String> into) {
        Matcher matcher = pattern.matcher(sql);
        while (matcher.find()) {
            into.add(matcher.group(1));
        }
    }

    @Test
    @DisplayName("every SQL file is listed as a step")
    void everyFileIsListedAsAStep() throws Exception {
        List<String> listed = HomelandSecuritySchemaMigrator.STEPS.stream()
                .map(MigrationStep::resourcePath)
                .toList();

        List<String> orphans;
        try (var walk = Files.list(MIGRATIONS)) {
            orphans = walk.map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".sql"))
                    .filter(name -> !listed.contains(name))
                    .toList();
        }

        Assertions.assertThat(orphans)
                .as("these migration files ship and nothing runs them, so the change they describe "
                        + "reaches no database")
                .isEmpty();
    }

    @Test
    @DisplayName("versions are unique and strictly ascending")
    void versionsAreUniqueAndAscending() {
        List<Integer> versions = HomelandSecuritySchemaMigrator.STEPS.stream()
                .map(MigrationStep::version)
                .toList();

        Assertions.assertThat(versions)
                .as("the migrator applies steps above the recorded version in list order, so a "
                        + "duplicate or out-of-order version silently skips a change")
                .doesNotHaveDuplicates()
                .isSorted();
        Assertions.assertThat(versions).allMatch(version -> version > 0, "versions start at 1");
    }

    @Test
    @DisplayName("no migration assumes its table already exists")
    void noMigrationAssumesItsTableExists() throws Exception {
        // Migrations run before the tables are created, so on a first boot the table a
        // step refers to is not there yet. A bare ALTER would fail and stop the plugin starting.
        List<String> unguarded = new ArrayList<>();
        for (MigrationStep step : HomelandSecuritySchemaMigrator.STEPS) {
            String sql = Files.readString(MIGRATIONS.resolve(step.resourcePath()));
            boolean touchesExistingTable = sql.toUpperCase(Locale.ROOT).contains("ALTER TABLE");
            boolean guarded = sql.contains("information_schema") || sql.contains("INFORMATION_SCHEMA");
            if (touchesExistingTable && !guarded) {
                unguarded.add(step.resourcePath());
            }
        }

        Assertions.assertThat(unguarded)
                .as("""
                        These migrations ALTER a table without first checking information_schema \
                        that it is there and in the state they expect.

                        Migration runs before the tables are created, so against a brand-new \
                        database the ALTER fails and the plugin does not start. Prepare either the \
                        real statement or 'DO 0' from a COUNT(*) over information_schema, as \
                        V1__rename_attack_z_column.sql does.""")
                .isEmpty();
    }
}
