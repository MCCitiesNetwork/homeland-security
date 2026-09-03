package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import java.lang.reflect.Field;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.democracyLib.api.database.DaoCrud;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandSecuritySchemaMigrator;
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

    private static final Path MIGRATIONS = Path.of("src/main/resources/migrations");
    private static final Path CHECKSUMS = Path.of("src/test/resources/schema/migration-checksums.txt");

    @Test
    @DisplayName("every migration step has its SQL file")
    void everyStepHasItsFile() {
        List<String> missing = new ArrayList<>();
        for (MigrationStep step : HomelandSecuritySchemaMigrator.STEPS) {
            if (!Files.exists(MIGRATIONS.resolve(step.resourcePath()))) {
                missing.add(step.resourcePath());
            }
        }

        assertThat(missing)
                .as("a step whose file is missing throws at boot, and the boot is what applies the "
                        + "schema, so the plugin will not start")
                .isEmpty();
    }

    @Test
    @DisplayName("a migration that has already shipped is never edited in place")
    void releasedMigrationsAreNeverEdited() throws Exception {
        Map<String, String> baseline = new TreeMap<>();
        for (String line : Files.readAllLines(CHECKSUMS)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.trim().split("\\s+");
            baseline.put(parts[0], parts[1]);
        }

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

        assertThat(changed)
                .as("a migration runs once and its version is recorded. Editing it afterwards "
                        + "changes what a fresh database gets and nothing whatsoever for one that "
                        + "already passed that version, so the fix reaches new servers and leaves "
                        + "production exactly as it was - which is what happened to V2. Add a new "
                        + "version instead. Listed here are the files and their new checksums.")
                .isEmpty();

        assertThat(unlisted)
                .as("a new migration needs a line in " + CHECKSUMS + " so that editing it later is "
                        + "caught. Add the lines printed here.")
                .isEmpty();

        assertThat(baseline.keySet())
                .as("these are listed as released migrations but the files are gone; a database "
                        + "part-way through the list can no longer be brought up to date")
                .isEmpty();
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

    private static final Pattern TABLE_CREATED = Pattern.compile(
            "CREATE\\s+TABLE(?:\\s+IF\\s+NOT\\s+EXISTS)?\\s+`([^`]+)`", Pattern.CASE_INSENSITIVE);

    @Test
    @DisplayName("every table a migration names is a table that exists")
    void everyTableAMigrationNamesExists() throws Exception {
        Set<String> real = new TreeSet<>(daoTableNames());
        real.addAll(tablesTheMigrationsCreateThemselves());
        real.add("schema_version"); // the migrator's own bookkeeping, created before any step runs

        Map<String, Set<String>> unknown = new TreeMap<>();
        for (Path file : migrationFiles()) {
            String sql = Files.readString(file);
            Set<String> named = new LinkedHashSet<>();
            collect(TABLE_IN_STATEMENT, sql, named);
            collect(TABLE_IN_GUARD, sql, named);
            named.removeAll(real);
            if (!named.isEmpty()) {
                unknown.put(file.getFileName().toString(), named);
            }
        }

        assertThat(unknown)
                .as("a migration aimed at a table that does not exist matches nothing and reports "
                        + "nothing: it is a no-op that looks applied, because the migrator records "
                        + "the version either way. V2 named murder_investigations while the table "
                        + "is murder-investigations, so the typo it was written to correct survived "
                        + "in production - and its own test passed, because the test created the "
                        + "wrong name too. A test can only tell you the migration agrees with "
                        + "itself; this is what tells you it agrees with the schema.")
                .isEmpty();
    }

    /** The tables the DAOs declare, read off the same field the generated DDL is built from. */
    private static Set<String> daoTableNames() throws Exception {
        Field tableName = DaoCrud.class.getDeclaredField("tableName");
        tableName.setAccessible(true);

        Set<String> names = new TreeSet<>();
        for (Class<?> repository : SchemaSnapshotTest.repositoryClasses()) {
            Object instance = repository.getConstructor(MySQLManager.class).newInstance((MySQLManager) null);
            names.add((String) tableName.get(instance));
        }
        return names;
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

        assertThat(orphans)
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

        assertThat(versions)
                .as("the migrator applies steps above the recorded version in list order, so a "
                        + "duplicate or out-of-order version silently skips a change")
                .doesNotHaveDuplicates()
                .isSorted();
        assertThat(versions).allMatch(version -> version > 0, "versions start at 1");
    }

    @Test
    @DisplayName("no migration assumes its table already exists")
    void noMigrationAssumesItsTableExists() throws Exception {
        // Migrations run before DatabaseBootstrap creates the tables, so on a first boot the table a
        // step refers to is not there yet. A bare ALTER would fail and stop the plugin starting.
        List<String> unguarded = new ArrayList<>();
        for (MigrationStep step : HomelandSecuritySchemaMigrator.STEPS) {
            String sql = Files.readString(MIGRATIONS.resolve(step.resourcePath()));
            boolean touchesExistingTable = sql.toUpperCase(java.util.Locale.ROOT).contains("ALTER TABLE");
            boolean guarded = sql.contains("information_schema") || sql.contains("INFORMATION_SCHEMA");
            if (touchesExistingTable && !guarded) {
                unguarded.add(step.resourcePath());
            }
        }

        assertThat(unguarded)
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
