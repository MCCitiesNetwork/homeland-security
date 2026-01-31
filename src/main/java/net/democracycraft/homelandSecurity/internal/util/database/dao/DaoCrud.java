package net.democracycraft.homelandSecurity.internal.util.database.dao;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Table;
import net.democracycraft.homelandSecurity.internal.util.database.table.DaoIntrospector;
import org.jspecify.annotations.NonNull;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.*;
import java.util.stream.Collectors;

/**
 * JDBC base implementation for annotated DAO interfaces.
 *
 * Goal: allow using the DAO interface (the same one used for DDL) also for writes,
 * without requiring dedicated Row classes.
 */
public abstract class DaoCrud<DaoType extends Dao> {

    protected final MySQLManager mysql;
    protected final Class<DaoType> daoType;
    protected final String tableName;
    protected final List<DaoIntrospector.DaoColumnSpec> columns;
    protected final Class<? extends Dao> implementationType;

    private final MethodHandle constructorHandle;
    private final DaoIntrospector.DaoColumnSpec[] constructorColumns;

    protected DaoCrud(MySQLManager mysql, Class<DaoType> daoType) {
        this.mysql = Objects.requireNonNull(mysql, "mysql");
        this.daoType = Objects.requireNonNull(daoType, "daoType");
        Table table = DaoIntrospector.requireDaoTableAnnotation(daoType);
        this.tableName = table.value();
        this.implementationType = table.implementation();
        this.columns = DaoIntrospector.columnsFromDao(daoType);

        try {
            var tuple = DaoIntrospector.resolveConstructor(implementationType, columns);
            MethodHandle hSpreader = tuple.handle();
            String[] paramNames = tuple.paramNames();

            if (paramNames != null) {
                this.constructorColumns = new DaoIntrospector.DaoColumnSpec[paramNames.length];
                for (int i = 0; i < paramNames.length; i++) {
                    this.constructorColumns[i] = findColumn(paramNames[i]);
                }
                this.constructorHandle = hSpreader.asSpreader(Object[].class, paramNames.length);
            } else {
                this.constructorColumns = null;
                this.constructorHandle = hSpreader;
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to resolve suitable constructor for " + implementationType.getName(), e);
        }
    }

    /** Inserts and returns the auto-generated key (if any). */
    public long insertReturningLongKey(DaoType entity) {
        return insertReturningLongKey(mysql.getConnection(), entity);
    }

    public long insertReturningLongKey(Connection conn, DaoType entity) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(entity, "entity");

        List<DaoIntrospector.DaoColumnSpec> insertCols = columns.stream().filter(daoColumnSpec -> !daoColumnSpec.autoIncrement()).toList();
        String colNames = insertCols.stream().map(daoColumnSpec -> "`" + daoColumnSpec.name() + "`").collect(Collectors.joining(","));
        String placeholders = insertCols.stream().map(daoColumnSpec -> "?").collect(Collectors.joining(","));

        String sql = "INSERT INTO `" + tableName + "` (" + colNames + ") VALUES (" + placeholders + ");";
        try (PreparedStatement preparedStatement = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < insertCols.size(); i++) {
                Object value = valueFor(entity, insertCols.get(i));
                preparedStatement.setObject(i + 1, normalize(value));
            }
            preparedStatement.executeUpdate();
            try (var preparedStatementGeneratedKeys = preparedStatement.getGeneratedKeys()) {
                if (preparedStatementGeneratedKeys.next()) return preparedStatementGeneratedKeys.getLong(1);
            }
            return -1L;
        } catch (Exception e) {
            throw new RuntimeException("insertReturningLongKey failed for table=" + tableName, e);
        }
    }

    /** Upsert by PK: requires a PK declared in the DAO. */
    public void upsert(DaoType entity) {
        upsert(mysql.getConnection(), entity);
    }

    public void upsert(Connection conn, DaoType entity) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(entity, "entity");

        List<DaoIntrospector.DaoColumnSpec> allCols = columns;
        List<DaoIntrospector.DaoColumnSpec> pkCols = allCols.stream().filter(DaoIntrospector.DaoColumnSpec::primaryKey).toList();
        if (pkCols.isEmpty()) {
            throw new IllegalStateException("DAO has no PK: " + daoType.getName());
        }

        String names = allCols.stream().map(c -> "`" + c.name() + "`").collect(Collectors.joining(","));
        String placeholders = allCols.stream().map(c -> "?").collect(Collectors.joining(","));

        String updates = allCols.stream()
                .filter(c -> !c.primaryKey())
                .map(c -> "`" + c.name() + "` = VALUES(`" + c.name() + "`)")
                .collect(Collectors.joining(","));

        String sql = "INSERT INTO `" + tableName + "` (" + names + ") VALUES (" + placeholders + ") ON DUPLICATE KEY UPDATE " + updates + ";";
        try (PreparedStatement preparedStatement = conn.prepareStatement(sql)) {
            for (int i = 0; i < allCols.size(); i++) {
                Object value = valueFor(entity, allCols.get(i));
                preparedStatement.setObject(i + 1, normalize(value));
            }
            preparedStatement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException("upsert failed for table=" + tableName, e);
        }
    }

    /** SELECT * FROM table. */
    public List<DaoType> selectAll() {
        return selectAll(mysql.getConnection());
    }

    /** SELECT * FROM table. */
    public List<DaoType> selectAll(Connection conn) {
        return selectWhere(conn, "", List.of());
    }

    /**
     * SELECT * FROM table WHERE {whereSql}
     *
     * whereSql must NOT include the "WHERE" keyword.
     */
    public List<DaoType> selectWhere(Connection conn, String whereSql, List<Object> params) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(whereSql, "whereSql");
        Objects.requireNonNull(params, "params");

        String selectCols = columns.stream().map(c -> "`" + c.name() + "`").collect(Collectors.joining(","));
        String sql = "SELECT " + selectCols + " FROM `" + tableName + "`" + (whereSql.isBlank() ? "" : " WHERE " + whereSql) + ";";

        try (PreparedStatement preparedStatement = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                preparedStatement.setObject(i + 1, normalize(params.get(i)));
            }
            try (ResultSet rs = preparedStatement.executeQuery()) {
                return materialize(rs);
            }
        } catch (Exception e) {
            throw new RuntimeException("selectWhere failed for table=" + tableName + " where=" + whereSql, e);
        }
    }

    public Optional<DaoType> selectOneWhere(Connection conn, String whereSql, List<Object> params) {
        List<DaoType> all = selectWhere(conn, whereSql, params);
        if (all.isEmpty()) return Optional.empty();
        return Optional.of(all.getFirst());
    }

    /**
     * SELECT * FROM table WHERE column IN (..)
     *<br>
     * Uses chunking to avoid too long SQL.
     */
    public List<DaoType> selectIn(Connection conn, String column, Collection<?> values) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(column, "column");
        Objects.requireNonNull(values, "values");
        if (values.isEmpty()) return List.of();

        int chunkSize = 500; // conservative to avoid max packet/query limits
        List<?> list = (values instanceof List<?> l) ? l : new ArrayList<>(values);

        List<DaoType> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i += chunkSize) {
            List<?> chunk = list.subList(i, Math.min(i + chunkSize, list.size()));

            String placeholders = chunk.stream().map(v -> "?").collect(Collectors.joining(","));
            String where = "`" + column + "` IN (" + placeholders + ")";

            List<Object> params = new ArrayList<>(chunk.size());
            params.addAll(chunk);

            out.addAll(selectWhere(conn, where, params));
        }
        return out;
    }

    protected List<DaoType> materialize(@NonNull ResultSet resultSet) throws Exception {
        List<DaoType> out = new ArrayList<>();

        ResultSetMetaData resultSetMetaData = resultSet.getMetaData();
        int colCount = resultSetMetaData.getColumnCount();

        // Column labels -> values per row
        while (resultSet.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= colCount; i++) {
                String label = resultSetMetaData.getColumnLabel(i);
                if (label == null || label.isBlank()) label = resultSetMetaData.getColumnName(i);
                row.put(label, resultSet.getObject(i));
            }
            out.add(materializeViaImplementation(row));
        }

        return out;
    }

    @SuppressWarnings("unchecked")
    protected DaoType materializeViaImplementation(Map<String, Object> row) {
        try {
            if (constructorColumns == null) {
                // Map constructor
                return (DaoType) constructorHandle.invoke(row);
            } else {
                // Args constructor
                Object[] args = new Object[constructorColumns.length];
                for (int i = 0; i < constructorColumns.length; i++) {
                    DaoIntrospector.DaoColumnSpec col = constructorColumns[i];
                    Object raw = valueFromRow(row, col.name());
                    // We need the type to coerce.
                    args[i] = coerce(raw, col.javaType());
                }
                // Handle is already adapted to accept Object[] via asSpreader
                return (DaoType) constructorHandle.invoke(args);
            }
        } catch (Throwable t) {
             throw new RuntimeException("Materialization failed for " + daoType.getName(), t);
        }
    }

    private DaoIntrospector.@NonNull DaoColumnSpec findColumn(String name) {
        for (var daoColumnSpec : columns) {
            if (daoColumnSpec.name().equalsIgnoreCase(name)) return daoColumnSpec;
        }
        throw new IllegalArgumentException("Unknown column: " + name + " in DAO " + daoType.getName());
    }

    protected Object valueFromRow(@NonNull Map<String, Object> row, String columnName) {
        // Column labels may come back with different casing depending on driver.
        if (row.containsKey(columnName)) return row.get(columnName);
        for (var stringObjectEntry : row.entrySet()) {
            if (stringObjectEntry.getKey() != null && stringObjectEntry.getKey().equalsIgnoreCase(columnName)) {
                return stringObjectEntry.getValue();
            }
        }
        return null;
    }

    protected Object coerce(Object raw, Class<?> returnType) {
        if (raw == null) {
            if (returnType.isPrimitive()) {
                if (returnType == boolean.class) return false;
                if (returnType == int.class) return 0;
                if (returnType == long.class) return 0L;
                if (returnType == double.class) return 0d;
                if (returnType == float.class) return 0f;
                if (returnType == short.class) return (short) 0;
                if (returnType == byte.class) return (byte) 0;
                if (returnType == char.class) return '\0';
            }
            return null;
        }

        if (returnType == UUID.class) {
            if (raw instanceof UUID u) return u;
            if (raw instanceof String s) return s.isBlank() ? null : UUID.fromString(s);
        }

        if (returnType == String.class) return String.valueOf(raw);

        switch (raw) {
            case Number number when (returnType == int.class || returnType == Integer.class) -> {
                return number.intValue();
            }
            case Number number when (returnType == long.class || returnType == Long.class) -> {
                return number.longValue();
            }
            case Number number when (returnType == double.class || returnType == Double.class) -> {
                return number.doubleValue();
            }
            case Number number when (returnType == float.class || returnType == Float.class) -> {
                return number.floatValue();
            }
            default -> {
            }
        }
        if (returnType == boolean.class || returnType == Boolean.class) {
            switch (raw) {
                case Boolean bool -> {
                    return bool;
                }
                case Number number -> {
                    return number.intValue() != 0;
                }
                case String string -> {
                    return string.equalsIgnoreCase("true") || string.equals("1");
                }
                default -> {
                }
            }
        }

        if (returnType == byte[].class) {
            if (raw instanceof byte[] b) return b;
        }

        return raw;
    }

    private Object valueFor(DaoType entity, DaoIntrospector.@NonNull DaoColumnSpec col) throws Exception {
        Method method = col.method();
        return method.invoke(entity);
    }

    protected Object normalize(Object value) {
        if (value == null) return null;
        if (value instanceof UUID u) return u.toString();
        return value;
    }
}
