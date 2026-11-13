package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.VoidChargeHolderRow;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A case or a charge DHS voided: who did it, when, why, and what it took off the records.
 *
 * @param caseId             the case voided, or the case a voided charge came from; null only for a
 *                           charge filed by hand
 * @param recordsErased      whether the eraser has taken the charges off the records yet. False means
 *                           the void stands but the records still carry them
 * @param chargesErased      how many charges the void holds. Not a column: counted from the snapshot
 * @param criminals          the players whose wanted points the void took off. Not a column: read
 *                           off the snapshot's charges
 * @param jailingsErased     how many jailings it took off records
 * @param playersReleased    how many players it let out of jail
 * @param fineCentsCancelled the most in fines it cancelled or refunded, in cents
 * @param reviewedAtEpochMs  when a reviewer marked it upheld, or null while it is left to review
 * @param reviewedBy         who marked it upheld, or null while it is left to review
 */
public record RecordVoid(
        @NotNull UUID voidUuid,
        @NotNull VoidKind kind,
        @Nullable UUID caseId,
        long voidedAtEpochMs,
        @NotNull UUID voidedBy,
        @NotNull String reason,
        boolean recordsErased,
        int chargesErased,
        @NotNull Set<UUID> criminals,
        int jailingsErased,
        int playersReleased,
        long fineCentsCancelled,
        @Nullable Long reviewedAtEpochMs,
        @Nullable UUID reviewedBy
) {

    public RecordVoid {
        criminals = Set.copyOf(criminals);
    }

    /** A void nobody has reviewed yet. */
    public RecordVoid(@NotNull UUID voidUuid, @NotNull VoidKind kind, @Nullable UUID caseId, long voidedAtEpochMs,
            @NotNull UUID voidedBy, @NotNull String reason, boolean recordsErased, int chargesErased,
            @NotNull Set<UUID> criminals, int jailingsErased, int playersReleased, long fineCentsCancelled) {
        this(voidUuid, kind, caseId, voidedAtEpochMs, voidedBy, reason, recordsErased, chargesErased, criminals,
                jailingsErased, playersReleased, fineCentsCancelled, null, null);
    }

    /** Whether a reviewer has marked it upheld. A void that is not is left to review. */
    public boolean isUpheld() {
        return reviewedAtEpochMs != null;
    }

    /** The row this void is stored as. */
    public @NotNull RecordVoidRow toRow() {
        return new RecordVoidRow(voidUuid, kind.name(), caseId, voidedAtEpochMs, voidedBy, reason,
                recordsErased, jailingsErased, playersReleased, fineCentsCancelled, reviewedAtEpochMs, reviewedBy);
    }

    /**
     * The void a stored row holds.
     *
     * @param holders the charge holders of any voids; only this void's are counted
     */
    public static @NotNull RecordVoid fromRow(@NotNull RecordVoidRow row, @NotNull List<VoidChargeHolderRow> holders) {
        List<VoidChargeHolderRow> own = holders.stream()
                .filter(holder -> holder.voidUuid().equals(row.voidUuid()))
                .toList();
        return fromOwnHolders(row, own);
    }

    /**
     * Every void the stored rows hold, in the order given. The holders are grouped by void in one
     * pass, so the boot reads two tables and nothing per void.
     *
     * @param holders the charge holders of every void
     */
    public static @NotNull List<RecordVoid> allFromRows(
            @NotNull List<RecordVoidRow> rows,
            @NotNull List<VoidChargeHolderRow> holders
    ) {
        Map<UUID, List<VoidChargeHolderRow>> byVoid = new HashMap<>();
        for (VoidChargeHolderRow holder : holders) {
            byVoid.computeIfAbsent(holder.voidUuid(), id -> new ArrayList<>()).add(holder);
        }
        return rows.stream()
                .map(row -> fromOwnHolders(row, byVoid.getOrDefault(row.voidUuid(), List.of())))
                .toList();
    }

    /** This void, once the eraser has taken its charges off the records. */
    public @NotNull RecordVoid withRecordsErased() {
        return new RecordVoid(voidUuid, kind, caseId, voidedAtEpochMs, voidedBy, reason, true, chargesErased,
                criminals, jailingsErased, playersReleased, fineCentsCancelled, reviewedAtEpochMs, reviewedBy);
    }

    /** This void, once a reviewer has marked it upheld. */
    public @NotNull RecordVoid withUpheld(long at, @NotNull UUID by) {
        return new RecordVoid(voidUuid, kind, caseId, voidedAtEpochMs, voidedBy, reason, recordsErased,
                chargesErased, criminals, jailingsErased, playersReleased, fineCentsCancelled, at, by);
    }

    private static @NotNull RecordVoid fromOwnHolders(@NotNull RecordVoidRow row, @NotNull List<VoidChargeHolderRow> own) {
        Set<UUID> criminals = new HashSet<>();
        for (VoidChargeHolderRow holder : own) {
            criminals.add(holder.criminalUniqueIdentifier());
        }
        return new RecordVoid(row.voidUuid(), VoidKind.valueOf(row.voidKind()),
                row.investigationUniqueIdentifier(), row.voidedAtEpochMs(), row.voidedByUniqueIdentifier(),
                row.reason(), row.recordsErased(), own.size(), criminals, row.jailingsErased(),
                row.playersReleased(), row.fineCentsCancelled(), row.reviewedAtEpochMs(),
                row.reviewedByUniqueIdentifier());
    }
}
