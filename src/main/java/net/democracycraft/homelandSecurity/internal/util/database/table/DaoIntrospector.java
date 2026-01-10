package net.democracycraft.homelandSecurity.internal.util.database.table;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Method;
import java.util.*;

/**
 * Reflection utilities for extracting column and constraint metadata from DAO interfaces.
 */
public final class DaoIntrospector {

    private DaoIntrospector() {
    }

    public static Table requireDaoTableAnnotation(Class<?> daoType) {
        Table ann = daoType.getAnnotation(Table.class);
        if (ann == null) throw new IllegalArgumentException("DAO is missing @DaoTable: " + daoType.getName());
        return ann;
    }

    public static List<DaoColumnSpec> columnsFromDao(Class<?> daoType) {
        List<DaoColumnSpec> out = new ArrayList<>();
        for (Method m : daoType.getMethods()) {
            if (m.getParameterCount() != 0) continue;
            if (m.getDeclaringClass() == Object.class) continue;

            Column col = m.getAnnotation(Column.class);
            PrimaryKey pk = m.getAnnotation(PrimaryKey.class);
            ForeignKey fk = m.getAnnotation(ForeignKey.class);
            Index[] indexes = m.getAnnotationsByType(Index.class);

            if (col == null && pk == null && fk == null && indexes.length == 0) {
                // Not a mapped column.
                continue;
            }

            String name = (col != null && !col.name().isBlank()) ? col.name() : deriveColumnName(m.getName());
            Class<?> returnType = m.getReturnType();

            boolean nullable = col == null || col.nullable();
            boolean unique = col != null && col.unique();

            SqlType declared = (col != null) ? col.type() : SqlType.CUSTOM;
            int length = (col != null) ? col.length() : -1;
            String sqlType = resolveSqlType(name, returnType, declared, length, (col != null ? col.sqlType() : ""));

            String defaultExpr = (col != null) ? col.defaultExpr() : "";

            boolean isPk = pk != null;
            boolean autoInc = pk != null && pk.autoIncrement();

            out.add(new DaoColumnSpec(m, name, returnType, nullable, unique, defaultExpr, isPk, autoInc, fk, indexes, sqlType));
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
}
