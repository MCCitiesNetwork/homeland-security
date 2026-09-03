package net.democracycraft.homelandSecurity.wiring;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ScanResult;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.democracycraft.democracyLib.api.database.DaoCrud;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Makes a schema change visible in review.
 * <p>
 * Tables are created with {@code CREATE TABLE IF NOT EXISTS}, which does nothing to a table that
 * already exists. So a column added or renamed on a DAO interface appears on a fresh database and
 * never appears on the production one, and nothing anywhere says so - the reads just come back
 * empty. {@code HomelandSecuritySchemaMigrator} is what actually applies such a change; this test is
 * what stops one being made without it.
 * <p>
 * The generated DDL is compared against a checked-in snapshot, so changing a table turns into a red
 * build and a diff in the pull request, where somebody has to write the matching migration.
 * <p>
 * Needs no database. The generated repositories only store the {@code MySQLManager} handed to them,
 * and build their column metadata by reflecting over the DAO interface, so a null works.
 * <p>
 * See {@code src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md} for how to change a table.
 */
class SchemaSnapshotTest {

    private static final Path SNAPSHOT = Path.of("src/test/resources/schema/expected-schema.sql");

    @Test
    @DisplayName("the generated schema matches the checked-in snapshot")
    void schemaMatchesTheCheckedInSnapshot() throws Exception {
        String actual = renderSchema();

        if (!Files.exists(SNAPSHOT)) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, actual);
            throw new AssertionError("No schema snapshot existed, so one was written to " + SNAPSHOT
                    + ". Review it and commit it.");
        }

        assertThat(actual)
                .as("""
                        The generated database schema has changed.

                        Add a migration - a .sql file under src/main/resources/migrations/ and a \
                        MigrationStep in HomelandSecuritySchemaMigrator.STEPS - and then update %s \
                        to match. CREATE TABLE IF NOT EXISTS will not apply this change to a table \
                        that already exists, so without the migration the column will be missing in \
                        production and every read of it will come back empty.

                        See src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md.""", SNAPSHOT)
                .isEqualTo(Files.readString(SNAPSHOT));
    }

    @Test
    @DisplayName("every table is created at boot")
    void everyTableIsCreatedAtBoot() throws Exception {
        String bootstrap = Files.readString(Path.of(
                "src/main/java/net/democracycraft/homelandSecurity/internal/util/database/DatabaseBootstrap.java"));

        List<String> missing = new ArrayList<>();
        for (Class<?> repository : repositoryClasses()) {
            if (!bootstrap.contains(repository.getSimpleName())) {
                missing.add(repository.getSimpleName());
            }
        }

        assertThat(missing)
                .as("these repositories exist but DatabaseBootstrap never creates their table, so "
                        + "the first query against them fails against a fresh database")
                .isEmpty();
    }

    private static String renderSchema() throws Exception {
        Method ddl = DaoCrud.class.getDeclaredMethod("generateCreateTableDDL");
        ddl.setAccessible(true);

        List<String> statements = new ArrayList<>();
        for (Class<?> repository : repositoryClasses()) {
            Object instance = repository.getConstructor(MySQLManager.class).newInstance((MySQLManager) null);
            statements.add((String) ddl.invoke(instance));
        }
        statements.sort(Comparator.naturalOrder());
        return String.join("\n\n", statements) + "\n";
    }

    /** Package-private so {@link MigrationsTest} can ask the same question of the same set. */
    static List<Class<?>> repositoryClasses() {
        try (ScanResult scan = new ClassGraph()
                .acceptPackages("net.democracycraft.homelandSecurity")
                .enableClassInfo()
                .scan()) {
            List<Class<?>> found = new ArrayList<>(scan.getSubclasses(DaoCrud.class.getName()).loadClasses());
            found.sort(Comparator.comparing(Class::getName));
            return found;
        }
    }
}
