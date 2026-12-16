package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Reads and writes {@code RecordVoid} and {@code RecordVoidCharge}.
 * <p>
 * The inserts are plain {@code INSERT}s, not upserts. A void is written once, and a charge can be
 * in one void only: when two DHS members void the same charge at once, the second transaction must
 * fail on the primary key rather than overwrite the first.
 */
public interface RecordVoidMapper {

    void insertVoid(@NotNull RecordVoidEntity entity);

    void insertCharge(@NotNull RecordVoidChargeEntity entity);

    /** Notes that the void's charges are off the records. Returns the rows changed: one, or none. */
    int markRecordsErased(@NotNull UUID voidUuid);

    /**
     * Notes that a reviewer upheld the void. Returns the rows changed: one, or none when the void is
     * gone or somebody upheld it first. The first reviewer's mark is kept.
     */
    int markUpheld(@NotNull UUID voidUuid, long reviewedAtEpochMs,
            @NotNull UUID reviewedBy);

    /** Every void, newest first. */
    @NotNull List<RecordVoidEntity> selectAll();

    /** The charges one void took off, oldest first. */
    @NotNull List<RecordVoidChargeEntity> selectCharges(@NotNull UUID voidUuid);

    /**
     * Each charge of every void, as the void and whose record it was on. A void's charge count and the
     * players it named both come from these, so the boot reads them in one query. A void with no
     * charges has no row.
     */
    @NotNull List<VoidChargeHolderEntity> selectChargeHolders();

    /** Deletes the void, and with it its charges. Returns the rows deleted: one, or none. */
    int deleteVoid(@NotNull UUID voidUuid);
}
