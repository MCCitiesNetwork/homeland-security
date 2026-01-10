package net.democracycraft.homelandSecurity.internal.util.database.table;

import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.*;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;

import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * AutoTable specialization that derives schema from a DAO interface.
 * <p>
 * This keeps the existing {@link AutoTable} implementation intact while enabling richer schema
 * definitions (foreign keys, unique constraints, indexes, etc.) via annotations.
 */
public final class DaoAutoTable extends AbstractTable {

    private final Class<? extends Dao> daoType;
    private final String tableName;

    public DaoAutoTable(MySQLManager mysql, Class<? extends Dao> daoType) {
        super(mysql);
        this.daoType = Objects.requireNonNull(daoType, "daoType");
        this.tableName = DaoIntrospector.requireDaoTableAnnotation(daoType).value();
    }

    @Override
    public String tableName() {
        return tableName;
    }

    @Override
    public void createTable() {
        List<DaoIntrospector.DaoColumnSpec> columns = DaoIntrospector.columnsFromDao(daoType);

        List<String> columnDefs = new ArrayList<>();
        List<String> constraints = new ArrayList<>();
        List<String> postCreate = new ArrayList<>();

        List<String> primaryKeyColumns = columns.stream()
                .filter(DaoIntrospector.DaoColumnSpec::primaryKey)
                .map(DaoIntrospector.DaoColumnSpec::name)
                .toList();
        if (!primaryKeyColumns.isEmpty()) {
            String pk = primaryKeyColumns.stream().map(c -> "`" + c + "`").collect(Collectors.joining(","));
            constraints.add("PRIMARY KEY (" + pk + ")");
        }

        for (DaoIntrospector.DaoColumnSpec c : columns) {
            // Column def
            StringBuilder def = new StringBuilder();
            def.append("`").append(c.name()).append("` ").append(c.resolvedSqlType());
            if (!c.nullable() || c.primaryKey()) def.append(" NOT NULL");
            if (c.defaultExpr() != null && !c.defaultExpr().isBlank()) def.append(" DEFAULT ").append(c.defaultExpr());
            if (c.autoIncrement()) def.append(" AUTO_INCREMENT");
            columnDefs.add(def.toString());

            if (c.unique()) {
                constraints.add("CONSTRAINT `uk_" + tableName + "_" + c.name() + "` UNIQUE (`" + c.name() + "`)");
            }

            ForeignKey foreignKey = c.foreignKey();
            if (foreignKey != null) {
                String refTable = DaoIntrospector.requireDaoTableAnnotation(foreignKey.referencesDao()).value();
                String fkName = foreignKey.name().isBlank() ? ("fk_" + tableName + "_" + c.name()) : foreignKey.name();
                constraints.add(
                        "CONSTRAINT `" + fkName + "` FOREIGN KEY (`" + c.name() + "`) REFERENCES `" + refTable + "`(`" + foreignKey.referencesColumn() + "`)" +
                                " ON DELETE " + foreignKey.onDelete().name().replace('_', ' ') +
                                " ON UPDATE " + foreignKey.onUpdate().name().replace('_', ' ')
                );
            }

            Index[] indexes = c.indexes();
            if (indexes != null) {
                for (Index idx : indexes) {
                    String idxName = idx.name().isBlank()
                            ? ((idx.unique() ? "uidx_" : "idx_") + tableName + "_" + c.name())
                            : idx.name();
                    postCreate.add("CREATE " + (idx.unique() ? "UNIQUE " : "") + "INDEX `" + idxName + "` ON `" + tableName + "`(`" + c.name() + "`);");
                }
            }
        }

        String ddl = "CREATE TABLE IF NOT EXISTS `" + tableName + "`(\n" +
                String.join(",\n", columnDefs) +
                (constraints.isEmpty() ? "" : ",\n" + String.join(",\n", constraints)) +
                "\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;";

        mysql.withConnection(conn -> {
            try (var st = conn.createStatement()) {
                st.execute(ddl);
            }
            for (String stmt : postCreate) {
                try (var st = conn.createStatement()) {
                    st.execute(stmt);
                } catch (SQLException ignored) {
                }
            }
            return null;
        });
    }

    /** Small helper for mapping Java types to SQL types, aligned with {@link Column}. */
    private static final class DaoAutoTableSql {
        private DaoAutoTableSql() {}

        static String typeFor(DaoIntrospector.DaoColumnSpec c) {
            Class<?> type = c.javaType();
            String name = c.name();
            if (type == String.class) {
                return switch (name) {
                    case "uuid" -> "VARCHAR(36)";
                    case "state" -> "TEXT";
                    default -> "VARCHAR(255)";
                };
            }
            if (type == int.class || type == Integer.class) return "INT";
            if (type == long.class || type == Long.class) return "BIGINT";
            if (type == double.class || type == Double.class) return "DOUBLE";
            if (type == float.class || type == Float.class) return "FLOAT";
            if (type == boolean.class || type == Boolean.class) return "BOOLEAN";
            if (type == java.util.UUID.class) return "VARCHAR(36)";
            if (type == byte[].class) return "BLOB";
            return "JSON";
        }
    }
}
