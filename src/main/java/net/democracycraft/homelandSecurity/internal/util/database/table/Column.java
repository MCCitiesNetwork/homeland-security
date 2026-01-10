package net.democracycraft.homelandSecurity.internal.util.database.table;

import java.util.UUID;

/**
 * Simple description of a SQL table column.
 *
 * Holds name, Java type, whether it is a primary key, and if it allows NULL values.
 */
public final class Column<T> {
    private final String name;
    private final Class<T> type;
    private final boolean primaryKey;
    private final boolean nullable;

    public Column(String name, Class<T> type, boolean primaryKey, boolean nullable) {
        this.name = name;
        this.type = type;
        this.primaryKey = primaryKey;
        this.nullable = nullable;
    }

    public String getName() { return name; }
    public Class<T> getType() { return type; }
    public boolean isPrimaryKey() { return primaryKey; }
    public boolean isNullable() { return nullable; }

    private String sqlType() {
        return sqlTypeFor(name, type);
    }

    private static String sqlTypeFor(String name, Class<?> type) {
        if (type == String.class) {
            // simple heuristic aligned with current usage
            if ("uuid".equals(name)) return "VARCHAR(36)";
            return "VARCHAR(255)";
        }
        if (type == UUID.class) return "VARCHAR(36)";
        if (type == int.class || type == Integer.class) return "INT";
        if (type == long.class || type == Long.class) return "BIGINT";
        if (type == double.class || type == Double.class) return "DOUBLE";
        if (type == float.class || type == Float.class) return "FLOAT";
        if (type == boolean.class || type == Boolean.class) return "BOOLEAN";
        if (type == byte[].class) return "BLOB";

        // fallback: treat unknown types as JSON
        return "JSON";
    }

    /**
     * @return the column DDL definition fragment used in CREATE TABLE.
     */
    public String definition() {
        String nullStr = nullable ? "" : "NOT NULL";
        String pkStr = primaryKey ? "PRIMARY KEY" : "";
        return ("`" + name + "` " + sqlType() + " " + nullStr + " " + pkStr).trim();
    }
}
