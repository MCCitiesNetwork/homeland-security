package com.minecraftcitiesnetwork.homelandsecurity.database;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.NotNull;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Stores a UUID in the {@code VARCHAR(36)} columns every table already has.
 */
public final class UuidStringTypeHandler extends BaseTypeHandler<UUID> {

    @Override
    public void setNonNullParameter(@NotNull PreparedStatement statement, int index, @NotNull UUID parameter, @Nullable JdbcType jdbcType)
            throws SQLException {
        statement.setString(index, parameter.toString());
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull ResultSet resultSet, @NotNull String columnName) throws SQLException {
        return parse(resultSet.getString(columnName));
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull ResultSet resultSet, int columnIndex) throws SQLException {
        return parse(resultSet.getString(columnIndex));
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull CallableStatement statement, int columnIndex) throws SQLException {
        return parse(statement.getString(columnIndex));
    }

    private static @Nullable UUID parse(@Nullable String value) {
        return value == null ? null : UUID.fromString(value);
    }
}
