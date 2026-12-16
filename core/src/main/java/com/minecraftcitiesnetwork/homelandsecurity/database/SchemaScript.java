package com.minecraftcitiesnetwork.homelandsecurity.database;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The {@code CREATE TABLE} statements shipped in {@code schema/tables.sql}, in the order they run.
 * <p>
 * The file is the whole schema: every table and every column the mappers read is declared there,
 * by hand, and nowhere else.
 */
public final class SchemaScript {

    public static final @NotNull String RESOURCE = "schema/tables.sql";

    private SchemaScript() {
    }

    /** The statements, parents first, without comments or their closing semicolons. */
    public static @NotNull List<String> statements() {
        try (InputStream in = SchemaScript.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " is missing from the jar");
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read " + RESOURCE, exception);
        }
    }

    /**
     * Splits on a semicolon that ends a line. None of the DDL holds one anywhere else, so this needs
     * no SQL parser.
     */
    static @NotNull List<String> parse(@NotNull String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : script.split("\n", -1)) {
            if (line.startsWith("--")) {
                continue;
            }
            if (line.endsWith(";")) {
                current.append(line, 0, line.length() - 1);
                String statement = current.toString().strip();
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
            } else {
                current.append(line).append('\n');
            }
        }
        if (!current.toString().isBlank()) {
            throw new IllegalStateException(RESOURCE + " ends with a statement that has no semicolon");
        }
        return statements;
    }
}
