package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidSnapshot;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidedCharge;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidMapper;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Reads and writes voids. Every call runs on the database executor; none completes on the main
 * thread.
 */
public final class RecordVoidStore {

    private final @NotNull HomelandDatabase database;

    public RecordVoidStore(@NotNull HomelandDatabase database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    /** Every void, newest first, each with the charges it holds counted. Two queries, for the whole table. */
    public @NotNull CompletableFuture<List<RecordVoid>> loadAll() {
        return database.query(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            return RecordVoid.allFromRows(mapper.selectAll(), mapper.selectChargeHolders());
        });
    }

    /** The charges one void took off, oldest first. */
    public @NotNull CompletableFuture<List<VoidedCharge>> charges(@NotNull UUID voidUuid) {
        return database.query(RecordVoidMapper.class, mapper -> mapper.selectCharges(voidUuid).stream()
                .map(VoidedCharge::fromRow)
                .toList());
    }

    /**
     * Writes the void and its charges in one transaction. A charge already in another void fails the
     * whole write, and nothing of it is stored.
     */
    public @NotNull CompletableFuture<Void> write(@NotNull VoidSnapshot snapshot) {
        UUID voidUuid = snapshot.header().voidUuid();
        return database.transaction(session -> {
            RecordVoidMapper mapper = session.getMapper(RecordVoidMapper.class);
            mapper.insertVoid(snapshot.header().toRow());
            snapshot.charges().forEach(charge -> mapper.insertCharge(charge.toRow(voidUuid)));
        });
    }

    /** Notes that the void's charges are off the records. Completes with the rows changed: one, or none. */
    public @NotNull CompletableFuture<Integer> markRecordsErased(@NotNull UUID voidUuid) {
        return database.write(RecordVoidMapper.class, mapper -> mapper.markRecordsErased(voidUuid));
    }

    /**
     * Notes that a reviewer upheld the void. Completes with the rows changed: one, or none when the
     * void is gone or somebody upheld it first.
     */
    public @NotNull CompletableFuture<Integer> markUpheld(@NotNull UUID voidUuid, long reviewedAtEpochMs,
            @NotNull UUID reviewedBy) {
        return database.write(RecordVoidMapper.class,
                mapper -> mapper.markUpheld(voidUuid, reviewedAtEpochMs, reviewedBy));
    }

    /** Deletes the void and its charges. Completes with the void rows deleted: one, or none. */
    public @NotNull CompletableFuture<Integer> delete(@NotNull UUID voidUuid) {
        return database.write(RecordVoidMapper.class, mapper -> mapper.deleteVoid(voidUuid));
    }
}
