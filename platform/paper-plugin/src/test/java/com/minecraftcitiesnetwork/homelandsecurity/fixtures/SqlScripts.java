package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Runs a checked-in SQL script, such as the tables before V10 or the V10 rollback, the way a person would. */
public final class SqlScripts {

    /** The tables as they were before V10 renamed them. */
    public static final @NotNull Path TABLES_BEFORE_V10 = Modules.plugin().resolve("src/test/resources/schema/tables-before-v10.sql");

    /** The tables of the production database at version 9, as its schema was dumped. */
    public static final @NotNull Path TABLES_PRODUCTION_BEFORE_V10 =
            Modules.plugin().resolve("src/test/resources/schema/tables-production-before-v10.sql");

    private SqlScripts() {
    }

    /** Runs every statement in the script, in order. */
    public static void run(@NotNull Connection connection, @NotNull Path script) throws IOException, SQLException {
        try (Statement statement = connection.createStatement()) {
            for (String sql : statements(script)) {
                statement.execute(sql);
            }
        }
    }

    /** A statement ends with a semicolon at the end of a line, as the shipped scripts' do. */
    public static @NotNull List<String> statements(@NotNull Path script) throws IOException {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : Files.readString(script, StandardCharsets.UTF_8).split("\n", -1)) {
            if (line.startsWith("--") || (current.isEmpty() && line.isBlank())) {
                continue;
            }
            current.append(line).append('\n');
            if (line.endsWith(";")) {
                statements.add(current.substring(0, current.length() - 2));
                current.setLength(0);
            }
        }
        return statements;
    }
}
