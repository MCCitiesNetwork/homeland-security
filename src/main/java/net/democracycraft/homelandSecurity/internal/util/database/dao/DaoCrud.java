package net.democracycraft.homelandSecurity.internal.util.database.dao;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Table;
import net.democracycraft.homelandSecurity.internal.util.database.table.DaoIntrospector;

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
    // Keep the declared implementation type available for future infra reuse.
    protected final Class<? extends Dao> implementationType;

    protected DaoCrud(MySQLManager mysql, Class<DaoType> daoType) {
        this.mysql = Objects.requireNonNull(mysql, "mysql");
        this.daoType = Objects.requireNonNull(daoType, "daoType");
        Table table = DaoIntrospector.requireDaoTableAnnotation(daoType);
        this.tableName = table.value();
        this.implementationType = table.implementation();
        this.columns = List.copyOf(DaoIntrospector.columnsFromDao(daoType));
    }

    /** Inserts and returns the auto-generated key (if any). */
    public long insertReturningLongKey(DaoType entity) {
        return insertReturningLongKey(mysql.getConnection(), entity);
    }

    public long insertReturningLongKey(Connection conn, DaoType entity) {
        Objects.requireNonNull(conn, "conn");
        Objects.requireNonNull(entity, "entity");

        List<DaoIntrospector.DaoColumnSpec> insertCols = columns.stream().filter(c -> !c.autoIncrement()).toList();
        String colNames = insertCols.stream().map(c -> "`" + c.name() + "`").collect(Collectors.joining(","));
        String placeholders = insertCols.stream().map(c -> "?").collect(Collectors.joining(","));

        String sql = "INSERT INTO `" + tableName + "` (" + colNames + ") VALUES (" + placeholders + ");";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < insertCols.size(); i++) {
                Object v = valueFor(entity, insertCols.get(i));
                ps.setObject(i + 1, normalize(v));
            }
            ps.executeUpdate();
            try (var rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getLong(1);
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
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < allCols.size(); i++) {
                Object v = valueFor(entity, allCols.get(i));
                ps.setObject(i + 1, normalize(v));
            }
            ps.executeUpdate();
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

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, normalize(params.get(i)));
            }
            try (ResultSet rs = ps.executeQuery()) {
                return materialize(rs);
            }
        } catch (Exception e) {
            throw new RuntimeException("selectWhere failed for table=" + tableName + " where=" + whereSql, e);
        }
    }

    public Optional<DaoType> selectOneWhere(Connection conn, String whereSql, List<Object> params) {
        List<DaoType> all = selectWhere(conn, whereSql, params);
        if (all.isEmpty()) return Optional.empty();
        return Optional.of(all.get(0));
    }

    /**
     * SELECT * FROM table WHERE column IN (..)
     *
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
            for (Object v : chunk) params.add(v);

            out.addAll(selectWhere(conn, where, params));
        }
        return out;
    }

    protected List<DaoType> materialize(ResultSet rs) throws Exception {
        List<DaoType> out = new ArrayList<>();

        ResultSetMetaData md = rs.getMetaData();
        int colCount = md.getColumnCount();

        // Column labels -> values per row
        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= colCount; i++) {
                String label = md.getColumnLabel(i);
                if (label == null || label.isBlank()) label = md.getColumnName(i);
                row.put(label, rs.getObject(i));
            }
            out.add(materializeViaImplementation(row));
        }

        return out;
    }

    @SuppressWarnings("unchecked")
    protected DaoType materializeViaImplementation(Map<String, Object> row) {
        Class<? extends Dao> impl = Objects.requireNonNull(implementationType, "implementationType");
        if (!daoType.isAssignableFrom(impl)) {
            throw new IllegalStateException("@Table(implementation) " + impl.getName() + " does not implement " + daoType.getName());
        }

        // Prefer a Map-based constructor if the implementation provides it
        try {
            var mapCtor = impl.getDeclaredConstructor(Map.class);
            mapCtor.setAccessible(true);
            return (DaoType) mapCtor.newInstance(row);
        } catch (NoSuchMethodException ignored) {
            // Fall through to column-ordered constructor.
        } catch (Throwable t) {
            throw new RuntimeException("Failed to materialize " + daoType.getName() + " via Map ctor: " + impl.getName(), t);
        }

        // Fallback: match constructor parameters to DAO columns (deterministic order from DaoIntrospector)
        Object[] args = new Object[columns.size()];
        Class<?>[] paramTypes = new Class<?>[columns.size()];
        for (int i = 0; i < columns.size(); i++) {
            DaoIntrospector.DaoColumnSpec c = columns.get(i);
            Object raw = valueFromRow(row, c.name());
            args[i] = coerce(raw, c.javaType());
            paramTypes[i] = c.javaType();
        }

        try {
            var ctor = impl.getDeclaredConstructor(paramTypes);
            ctor.setAccessible(true);
            return (DaoType) ctor.newInstance(args);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(
                    "No compatible constructor found for " + impl.getName() + ". Expected either (Map<String,Object>) or (" +
                            Arrays.stream(paramTypes).map(Class::getSimpleName).collect(Collectors.joining(",")) + ")",
                    e
            );
        } catch (Throwable t) {
            throw new RuntimeException("Failed to materialize " + daoType.getName() + " via ctor: " + impl.getName(), t);
        }
    }

    protected Object valueFromRow(Map<String, Object> row, String columnName) {
        // Column labels may come back with different casing depending on driver.
        if (row.containsKey(columnName)) return row.get(columnName);
        for (var e : row.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(columnName)) {
                return e.getValue();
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

        if ((returnType == int.class || returnType == Integer.class) && raw instanceof Number n) return n.intValue();
        if ((returnType == long.class || returnType == Long.class) && raw instanceof Number n) return n.longValue();
        if ((returnType == double.class || returnType == Double.class) && raw instanceof Number n) return n.doubleValue();
        if ((returnType == float.class || returnType == Float.class) && raw instanceof Number n) return n.floatValue();
        if (returnType == boolean.class || returnType == Boolean.class) {
            if (raw instanceof Boolean b) return b;
            if (raw instanceof Number n) return n.intValue() != 0;
            if (raw instanceof String s) return s.equalsIgnoreCase("true") || s.equals("1");
        }

        if (returnType == byte[].class) {
            if (raw instanceof byte[] b) return b;
        }

        return raw;
    }

    private Object valueFor(DaoType entity, DaoIntrospector.DaoColumnSpec col) throws Exception {
        Method m = col.method();
        return m.invoke(entity);
    }

    protected Object normalize(Object value) {
        if (value == null) return null;
        if (value instanceof UUID u) return u.toString();
        return value;
    }
}
