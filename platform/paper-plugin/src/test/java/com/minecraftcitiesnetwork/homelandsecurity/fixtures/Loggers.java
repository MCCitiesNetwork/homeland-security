package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

/** Loggers for tests. */
public final class Loggers {

    private Loggers() {
    }

    /** A logger that keeps what it is told off the build's console. */
    public static @NotNull Logger quiet(@NotNull String name) {
        Logger logger = Logger.getLogger(name);
        logger.setUseParentHandlers(false);
        return logger;
    }

    /** A logger of its own that keeps every line it is told, for a test that asks what was logged. */
    public static @NotNull Recorded recording() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.setLevel(Level.ALL);
        List<LogRecord> records = new CopyOnWriteArrayList<>();
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return new Recorded(logger, records);
    }

    /** A logger and what has been logged through it. */
    public record Recorded(@NotNull Logger logger, @NotNull List<LogRecord> records) {

        /** The messages logged at {@code level}, in order. */
        public @NotNull List<String> messages(@NotNull Level level) {
            return records.stream().filter(record -> record.getLevel().equals(level)).map(LogRecord::getMessage).toList();
        }
    }
}
