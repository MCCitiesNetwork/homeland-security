package net.democracycraft.homelandSecurity.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ResultMap;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.reflection.ParamNameResolver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Every statement every mapper holds is one MySQL accepts against the schema the boot creates.
 * <p>
 * Each statement's SQL is built the way MyBatis builds it for a call - a {@code <script>} with a
 * one-element list - and MySQL is asked to {@code PREPARE} it, placeholders and all. The server
 * parses it and resolves every table and column it names, so a column a mapper names that
 * {@code tables.sql} does not have fails here rather than at its first call in production. A
 * select is also held to the row it fills: every component of the record must have a column of
 * its name in the result, since that is how a row is filled.
 */
@Testcontainers(disabledWithoutDocker = true)
class MapperStatementsIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    /**
     * Statements that cannot be prepared, by id, with the reason. Empty: every statement can be.
     * One added here is one the server no longer checks, so say why.
     */
    private static final Map<String, String> CANNOT_PREPARE = Map.of();

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    @Test
    @DisplayName("MySQL prepares every mapper statement, and every select fills its row by name")
    void everyStatementPrepares() throws Exception {
        Configuration configuration = database.configuration();
        // Each statement is held under its full id and its short name; the full ids name each once.
        Set<String> ids = new TreeSet<>();
        for (String name : configuration.getMappedStatementNames()) {
            if (name.contains(".")) {
                ids.add(name);
            }
        }
        assertThat(ids).as("the mapped statements").isNotEmpty();

        Map<String, String> refused = new TreeMap<>();
        List<String> checked = new ArrayList<>();
        // Server-side prepares, and no quiet fallback to the driver's own when the server refuses.
        String url = MYSQL.getJdbcUrl() + (MYSQL.getJdbcUrl().contains("?") ? "&" : "?")
                + "useServerPrepStmts=true&emulateUnsupportedPstmts=false";
        try (Connection connection = DriverManager.getConnection(url, MYSQL.getUsername(), MYSQL.getPassword())) {
            for (String id : ids) {
                if (CANNOT_PREPARE.containsKey(id)) {
                    continue;
                }
                MappedStatement statement = configuration.getMappedStatement(id);
                String sql = statement.getBoundSql(sampleParameter(configuration, id)).getSql();
                try (PreparedStatement prepared = connection.prepareStatement(sql)) {
                    if (statement.getSqlCommandType() == SqlCommandType.SELECT) {
                        String unfilled = unfilledComponents(statement, prepared.getMetaData());
                        if (!unfilled.isEmpty()) {
                            refused.put(id, "no column fills " + unfilled);
                        }
                    }
                    checked.add(id);
                } catch (SQLException exception) {
                    refused.put(id, exception.getMessage());
                }
            }
        }

        assertThat(refused).as("statements MySQL refused, or rows a select cannot fill").isEmpty();
        assertThat(checked).as("statements checked").hasSize(ids.size() - CANNOT_PREPARE.size());
    }

    /** The parameter object MyBatis would build for a call of the mapper method, with sample values. */
    private static Object sampleParameter(Configuration configuration, String id) throws Exception {
        int dot = id.lastIndexOf('.');
        Class<?> mapper = Class.forName(id.substring(0, dot));
        String methodName = id.substring(dot + 1);
        Method method = Arrays.stream(mapper.getMethods())
                .filter(candidate -> candidate.getName().equals(methodName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No method behind " + id));
        Object[] args = Arrays.stream(method.getParameterTypes()).map(MapperStatementsIT::sample).toArray();
        return new ParamNameResolver(configuration, method).getNamedParams(args);
    }

    private static Object sample(Class<?> type) {
        if (type == UUID.class) {
            return UUID.randomUUID();
        }
        if (type == String.class) {
            return "sample";
        }
        if (type == int.class || type == Integer.class) {
            return 1;
        }
        if (type == long.class || type == Long.class) {
            return 1L;
        }
        if (type == double.class || type == Double.class) {
            return 1.0;
        }
        if (type == float.class || type == Float.class) {
            return 1.0f;
        }
        if (type == boolean.class || type == Boolean.class) {
            return true;
        }
        if (type == byte[].class) {
            return new byte[]{1};
        }
        if (Collection.class.isAssignableFrom(type)) {
            return List.of(UUID.randomUUID());
        }
        if (type.isRecord()) {
            RecordComponent[] components = type.getRecordComponents();
            Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            try {
                return type.getDeclaredConstructor(types).newInstance(Arrays.stream(types).map(MapperStatementsIT::sample).toArray());
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Cannot build a sample " + type.getName(), exception);
            }
        }
        throw new IllegalArgumentException("No sample for a parameter of type " + type.getName());
    }

    /** The components of the select's row record that no column of the result names; empty when all are. */
    private static String unfilledComponents(MappedStatement statement, ResultSetMetaData metaData) throws SQLException {
        Set<String> columns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (int column = 1; column <= metaData.getColumnCount(); column++) {
            columns.add(metaData.getColumnLabel(column).replace("_", ""));
        }
        List<String> unfilled = new ArrayList<>();
        for (ResultMap resultMap : statement.getResultMaps()) {
            Class<?> type = resultMap.getType();
            if (!type.isRecord()) {
                continue;
            }
            for (RecordComponent component : type.getRecordComponents()) {
                if (!columns.contains(component.getName())) {
                    unfilled.add(component.getName());
                }
            }
        }
        return String.join(", ", unfilled);
    }
}
