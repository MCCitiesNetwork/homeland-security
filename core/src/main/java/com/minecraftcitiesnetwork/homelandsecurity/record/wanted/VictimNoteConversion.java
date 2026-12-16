package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Turns the victim a hand-filed wanted point names from a name into an account, once.
 * <p>
 * The charge form looked the victim up and then stored only their name, as a note:
 * {@code Victim: Steve}. A name goes stale when the player renames, and a note cannot be asked
 * which points name a given player. New points store the account. This fills it in for the old
 * ones, by looking each distinct name up again, and clears the note it came from.
 * <p>
 * Run at every start. It asks only about notes that are still there, so once every name has
 * resolved it reads one empty answer and does nothing. A name that no account owns any more, or
 * that could not be looked up, keeps its note and is shown as it was stored.
 * <p>
 * A name is looked up as it stands today. An account renamed since the point was filed, whose old
 * name somebody else has taken, would resolve to that somebody. Each conversion is logged for that
 * reason: there are few names, and the list can be read through.
 */
public final class VictimNoteConversion {

    private static final @NotNull String LABEL = "Victim: ";

    /** How long one name may take to look up before it is left for the next start. */
    public static final @NotNull Duration LOOKUP_LIMIT = Duration.ofSeconds(15);

    private final @NotNull HomelandDatabase database;
    private final @NotNull Function<String, CompletableFuture<Optional<UUID>>> accounts;
    private final @NotNull Consumer<Converted> converted;
    private final @NotNull Logger logger;

    /**
     * @param accounts  the account a name belongs to, empty for a name nobody owns; a failed
     *                  future when the lookup could not be made
     * @param converted told each note that now names an account, once the table holds it. Called
     *                  off the main thread. For the records already in memory, which were read
     *                  before this and would otherwise show the name until the next start. One
     *                  that throws costs only the telling: the name is still converted
     */
    public VictimNoteConversion(
            @NotNull HomelandDatabase database,
            @NotNull Function<String, CompletableFuture<Optional<UUID>>> accounts,
            @NotNull Consumer<Converted> converted,
            @NotNull Logger logger) {
        this.database = Objects.requireNonNull(database, "database");
        this.accounts = Objects.requireNonNull(accounts, "accounts");
        this.converted = Objects.requireNonNull(converted, "converted");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * A note the table has just given its account.
     *
     * @param note   the note as it was stored, label and all
     * @param name   the name it gave, which is what the points now keep in its place
     * @param victim the account that name belongs to
     */
    public record Converted(@NotNull String note, @NotNull String name, @NotNull UUID victim) {
    }

    /**
     * @param converted the names that resolved
     * @param unowned   the names no account owns
     * @param failed    the names whose lookup could not be made, left for the next start
     */
    public record Result(@NotNull List<String> converted, @NotNull List<String> unowned, @NotNull List<String> failed) {
    }

    /** The name a note gives its victim, or empty for a note that is not a victim's. */
    public static @NotNull Optional<String> nameIn(@NotNull String note) {
        if (!note.startsWith(LABEL)) {
            return Optional.empty();
        }
        String name = note.substring(LABEL.length()).strip();
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }

    /** Converts what is left to convert, one name after another. */
    public @NotNull CompletableFuture<Result> run() {
        return database.query(WantedLevelHistoryMapper.class, WantedLevelHistoryMapper::selectVictimNotes)
                .thenCompose(notes -> {
                    Result result = new Result(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                    CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
                    for (String note : notes) {
                        Optional<String> name = nameIn(note);
                        if (name.isPresent()) {
                            chain = chain.thenCompose(_ -> convert(note, name.get(), result));
                        }
                    }
                    return chain.thenApply(_ -> result);
                })
                .whenComplete((result, failure) -> {
                    if (failure != null) {
                        reportFailure(failure);
                    } else {
                        report(result);
                    }
                });
    }

    private @NotNull CompletableFuture<Void> convert(@NotNull String note, @NotNull String name, @NotNull Result result) {
        return lookUp(name).handle((victim, failure) -> {
            if (failure != null) {
                result.failed().add(name);
                return CompletableFuture.<Void>completedFuture(null);
            }
            if (victim.isEmpty()) {
                result.unowned().add(name);
                return CompletableFuture.<Void>completedFuture(null);
            }
            UUID account = victim.get();
            return database.write(WantedLevelHistoryMapper.class, mapper -> mapper.fillVictim(note, name, account))
                    .thenAccept(rows -> {
                        result.converted().add(name);
                        StyledLog.entry("Records", "Gave a hand-filed wanted point's victim their account")
                                .field("name", name)
                                .field("account", account)
                                .field("points", rows)
                                .info(logger);
                        tellTheRecordsInMemory(new Converted(note, name, account));
                    })
                    // One name that cannot be written is left for the next start, and the names
                    // after it are still tried.
                    .exceptionally(notWritten -> {
                        result.failed().add(name);
                        return null;
                    });
        }).thenCompose(Function.identity());
    }

    /**
     * Tells the records in memory of a note the table now holds. The row is written whatever they
     * say: a callback that throws - the scheduler refusing a task as the plugin stops - leaves the
     * name converted, and those records show it until the next start reads the table again.
     */
    private void tellTheRecordsInMemory(@NotNull Converted note) {
        try {
            converted.accept(note);
        } catch (RuntimeException notTold) {
            StyledLog.entry("Records",
                            "A victim's account was stored, but the records in memory could not be told; they show the name until the next start")
                    .field("name", note.name())
                    .warn(logger, notTold);
        }
    }

    /**
     * The account a name belongs to, or nothing for a name nobody owns. A lookup that throws is a
     * lookup that failed.
     */
    private @NotNull CompletableFuture<Optional<UUID>> lookUp(@NotNull String name) {
        try {
            return accounts.apply(name);
        } catch (RuntimeException thrown) {
            return CompletableFuture.failedFuture(thrown);
        }
    }

    private void reportFailure(@NotNull Throwable failure) {
        StyledLog.entry("Records", "Could not read the wanted points that name a victim by name; they stay as they are")
                .warn(logger, failure);
    }

    private void report(@NotNull Result result) {
        if (!result.unowned().isEmpty()) {
            StyledLog.entry("Records", "No account owns these victims' names any more; their wanted points keep the name as it was filed")
                    .field("names", String.join(", ", result.unowned()))
                    .warn(logger);
        }
        if (!result.failed().isEmpty()) {
            StyledLog.entry("Records", "These victims' names could not be looked up; they are tried again at the next start")
                    .field("names", String.join(", ", result.failed()))
                    .warn(logger);
        }
    }
}
