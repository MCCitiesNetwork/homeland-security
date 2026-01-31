package net.democracycraft.homelandSecurity.internal.util.database.table;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import org.jetbrains.annotations.NotNull;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reflection utilities for extracting column and constraint metadata from DAO interfaces.
 */
public final class DaoIntrospector {

    private static final Map<Class<?>, List<DaoColumnSpec>> COLUMNS_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, ConstructorResolution> CONSTRUCTOR_CACHE = new ConcurrentHashMap<>();

    private DaoIntrospector() {
    }

    public static Table requireDaoTableAnnotation(Class<?> daoType) {
        Table ann = daoType.getAnnotation(Table.class);
        if (ann == null) throw new IllegalArgumentException("DAO is missing @DaoTable: " + daoType.getName());
        return ann;
    }

    public static List<DaoColumnSpec> columnsFromDao(Class<?> daoType) {
        return COLUMNS_CACHE.computeIfAbsent(daoType, DaoIntrospector::computeColumnsFromDao);
    }

    private static List<DaoColumnSpec> computeColumnsFromDao(Class<?> daoType) {
        List<DaoColumnSpec> out = new ArrayList<>();
        for (Method method : daoType.getMethods()) {
            if (method.getParameterCount() != 0) continue;
            if (method.getDeclaringClass() == Object.class) continue;

            Column column = method.getAnnotation(Column.class);
            PrimaryKey primaryKey = method.getAnnotation(PrimaryKey.class);
            ForeignKey foreignKey = method.getAnnotation(ForeignKey.class);
            Index[] indexes = method.getAnnotationsByType(Index.class);

            if (column == null && primaryKey == null && foreignKey == null && indexes.length == 0) {
                // Not a mapped column.
                continue;
            }

            String name = (column != null && !column.name().isBlank()) ? column.name() : deriveColumnName(method.getName());
            Class<?> returnType = method.getReturnType();

            boolean nullable = column == null || column.nullable();
            boolean unique = column != null && column.unique();

            SqlType declared = (column != null) ? column.type() : SqlType.CUSTOM;
            int length = (column != null) ? column.length() : -1;
            String sqlType = resolveSqlType(name, returnType, declared, length, (column != null ? column.sqlType() : ""));

            String defaultExpr = (column != null) ? column.defaultExpr() : "";

            boolean isPk = primaryKey != null;
            boolean autoInc = primaryKey != null && primaryKey.autoIncrement();

            out.add(new DaoColumnSpec(method, name, returnType, nullable, unique, defaultExpr, isPk, autoInc, foreignKey, indexes, sqlType));
        }

        if (out.isEmpty()) {
            throw new IllegalArgumentException("DAO defines no columns: " + daoType.getName());
        }

        // deterministic
        out.sort(Comparator.comparing(DaoColumnSpec::name));
        return out;
    }

    private static String deriveColumnName(String methodName) {
        if (methodName.startsWith("get") && methodName.length() > 3) {
            String tail = methodName.substring(3);
            return Character.toLowerCase(tail.charAt(0)) + tail.substring(1);
        }
        if (methodName.startsWith("is") && methodName.length() > 2) {
            String tail = methodName.substring(2);
            return Character.toLowerCase(tail.charAt(0)) + tail.substring(1);
        }
        return methodName;
    }

    private static String resolveSqlType(String columnName, Class<?> javaType, SqlType declared, int length, String custom) {
        if (declared != null && declared != SqlType.CUSTOM) {
            // Support a length modifier for common parameterized types.
            if (length > 0) {
                return switch (declared) {
                    case VARCHAR, CHAR, VARBINARY, BINARY -> declared.name() + "(" + length + ")";
                    default -> declared.name();
                };
            }
            return declared.name();
        }
        if (custom != null && !custom.isBlank()) {
            return custom.trim();
        }
        return inferSqlType(columnName, javaType);
    }

    private static String inferSqlType(String columnName, Class<?> javaType) {
        return getString(columnName, javaType);
    }

    @NotNull
    static String getString(String columnName, Class<?> javaType) {
        if (javaType == String.class) {
            return switch (columnName) {
                case "uuid" -> "VARCHAR(36)";
                case "state" -> "TEXT";
                default -> "VARCHAR(255)";
            };
        }
        if (javaType == int.class || javaType == Integer.class) return "INT";
        if (javaType == long.class || javaType == Long.class) return "BIGINT";
        if (javaType == double.class || javaType == Double.class) return "DOUBLE";
        if (javaType == float.class || javaType == Float.class) return "FLOAT";
        if (javaType == boolean.class || javaType == Boolean.class) return "BOOLEAN";
        if (javaType == UUID.class) return "VARCHAR(36)";
        if (javaType == byte[].class) return "BLOB";
        return "JSON";
    }

    public record DaoColumnSpec(
            Method method,
            String name,
            Class<?> javaType,
            boolean nullable,
            boolean unique,
            String defaultExpr,
            boolean primaryKey,
            boolean autoIncrement,
            ForeignKey foreignKey,
            Index[] indexes,
            String resolvedSqlType
    ) {
    }

    public record ConstructorResolution(MethodHandle handle, String[] paramNames) {}

    public static ConstructorResolution resolveConstructor(Class<?> impl, List<DaoColumnSpec> cols) {
        return CONSTRUCTOR_CACHE.computeIfAbsent(impl, k -> {
            try {
                return computeConstructorResolution(k, cols);
            } catch (Exception e) {
                throw new RuntimeException("Failed to resolve constructor for " + impl.getName(), e);
            }
        });
    }

    private static ConstructorResolution computeConstructorResolution(Class<?> impl, List<DaoColumnSpec> cols) throws Exception {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();

       // Check for @PersistenceConstructor
        for (Constructor<?> c : impl.getConstructors()) {
            if (c.isAnnotationPresent(PersistenceConstructor.class)) {
                PersistenceConstructor pc = c.getAnnotation(PersistenceConstructor.class);
                String[] names = pc.value();
                if (names.length == 0) {
                    if (c.getParameterCount() != cols.size()) {
                        throw new IllegalStateException("@PersistenceConstructor param count mismatch");
                    }
                    // Assuming alphabetical order of properties
                    names = cols.stream().map(DaoColumnSpec::name).toArray(String[]::new);
                }
                return new ConstructorResolution(lookup.unreflectConstructor(c), names);
            }
        }

        // Check for Map constructor
        try {
            Constructor<?> mapCtor = impl.getDeclaredConstructor(Map.class);
            return new ConstructorResolution(lookup.unreflectConstructor(mapCtor), null);
        } catch (NoSuchMethodException ignored) {
        }

        // Fallback: Alphabetical Column matching
        Class<?>[] paramTypes = cols.stream().map(DaoColumnSpec::javaType).toArray(Class[]::new);
        try {
            Constructor<?> c = impl.getDeclaredConstructor(paramTypes);
            String[] names = cols.stream().map(DaoColumnSpec::name).toArray(String[]::new);
            return new ConstructorResolution(lookup.unreflectConstructor(c), names);
        } catch (NoSuchMethodException ignored) {
        }

        throw new IllegalStateException("No compatible constructor found for " + impl.getName() +
                ". Expected @PersistenceConstructor, Map<String, Object>, or alphabetically/type matching columns.");
    }
}
