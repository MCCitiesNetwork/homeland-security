package com.minecraftcitiesnetwork.homelandsecurity.wiring;

import org.assertj.core.api.Assertions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.minecraftcitiesnetwork.homelandsecurity.database.DatabaseMappers;
import com.minecraftcitiesnetwork.homelandsecurity.database.SchemaScript;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;

/**
 * Makes a schema change visible in review.
 * <p>
 * Tables are created with {@code CREATE TABLE IF NOT EXISTS}, which does nothing to a table that
 * already exists. So a column added or renamed in {@code schema/tables.sql} appears on a fresh
 * database and never appears on the production one, and nothing anywhere says so - the reads just
 * come back empty. {@code HomelandSecuritySchemaMigrator} is what actually applies such a change;
 * this test is what stops one being made without it.
 * <p>
 * The shipped DDL is compared against a checked-in snapshot, statement for statement, so changing a
 * table turns into a red build and a diff in the pull request, where somebody has to write the
 * matching migration. The snapshot is sorted by table; {@code tables.sql} is in the order the
 * foreign keys need.
 * <p>
 * That a mapper's tables and columns exist is MySQL's to say, not a pattern's: {@code
 * MapperStatementsIT} has the server prepare every statement against the shipped schema.
 * <p>
 * See {@code src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md} for how to change a table.
 */
class SchemaSnapshotTest {

    private static final Path SNAPSHOT = Modules.plugin().resolve("src/test/resources/schema/expected-schema.sql");

    private static final Pattern CREATED_TABLE = Pattern.compile("CREATE TABLE IF NOT EXISTS `([^`]+)`");

    @Test
    @DisplayName("the shipped schema matches the checked-in snapshot")
    void schemaMatchesTheCheckedInSnapshot() throws Exception {
        List<String> statements = new ArrayList<>(SchemaScript.statements());
        statements.sort(Comparator.naturalOrder());
        String actual = String.join("\n\n", statements) + "\n";

        Assertions.assertThat(actual)
                .as("""
                        The shipped database schema has changed.

                        Add a migration - a .sql file under core/src/main/resources/sql/migrations/ and a \
                        MigrationStep in HomelandSecuritySchemaMigrator.STEPS - and then update %s \
                        to match. CREATE TABLE IF NOT EXISTS will not apply this change to a table \
                        that already exists, so without the migration the column will be missing in \
                        production and every read of it will come back empty.

                        See src/test/resources/schema/KNOWN-SCHEMA-ISSUES.md.""", SNAPSHOT)
                .isEqualTo(Files.readString(SNAPSHOT));
    }

    @Test
    @DisplayName("every table is created once")
    void everyTableIsCreatedOnce() {
        List<String> created = createdTables();
        Assertions.assertThat(created).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("every table created at boot is read by something")
    void everyCreatedTableIsUsed() throws Exception {
        Set<String> used = new TreeSet<>(tablesInMapperStatements());

        List<String> unused = new ArrayList<>();
        for (String table : createdTables()) {
            if (!used.contains(table)) {
                unused.add(table);
            }
        }

        Assertions.assertThat(unused)
                .as("tables.sql creates these and no mapper in DatabaseMappers.ALL names them - either "
                        + "a mapper is missing from that list, or the table is dead")
                .isEmpty();
    }

    /** Package-private so {@link MigrationsTest} can ask the same question of the same set. */
    static List<String> createdTables() {
        List<String> tables = new ArrayList<>();
        for (String statement : SchemaScript.statements()) {
            Matcher matcher = CREATED_TABLE.matcher(statement);
            if (matcher.find()) {
                tables.add(matcher.group(1));
            }
        }
        return tables;
    }

    /**
     * A table where a statement names one, quoted or not: every mapper backticks its table, and the
     * pattern takes either. {@code ON DUPLICATE KEY UPDATE} is followed by a column.
     */
    private static final Pattern TABLE_IN_STATEMENT = Pattern.compile(
            "(?:INSERT\\s+INTO|DELETE\\s+FROM|(?<!KEY\\s)UPDATE|FROM|JOIN)\\s+(?:`([^`]+)`|([A-Za-z_][A-Za-z0-9_]*))",
            Pattern.CASE_INSENSITIVE);

    private static Set<String> tablesInMapperStatements() {
        return mapperSql().stream()
                .flatMap(sql -> TABLE_IN_STATEMENT.matcher(sql).results())
                .map(found -> found.group(1) != null ? found.group(1) : found.group(2))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static List<String> mapperSql() {
        return DatabaseMappers.ALL.stream()
                .flatMap(mapper -> Arrays.stream(mapper.getMethods()))
                .flatMap(method -> Arrays.stream(method.getAnnotations()))
                .map(annotation -> switch (annotation) {
                    case Select select -> select.value();
                    case Insert insert -> insert.value();
                    case Update update -> update.value();
                    case Delete delete -> delete.value();
                    default -> new String[0];
                })
                .map(value -> String.join(" ", value))
                .toList();
    }
}
