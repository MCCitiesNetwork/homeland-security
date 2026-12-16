package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * A case or a charge DHS voided: who did it, when, why, and what it took off the records.
 *
 * @param caseId             the case voided, or the case a voided charge came from; empty only for a
 *                           charge filed by hand
 * @param recordsErased      whether the eraser has taken the charges off the records yet. False means
 *                           the void stands but the records still carry them
 * @param chargesErased      how many charges the void holds. Not a column: counted from the snapshot
 * @param criminals          the players whose wanted points the void took off. Not a column: read
 *                           off the snapshot's charges
 * @param jailingsErased     how many jailings it took off records
 * @param playersReleased    how many players it let out of jail
 * @param fineCentsCancelled the most in fines it cancelled or refunded, in cents
 * @param reviewedAtEpochMs  when a reviewer marked it upheld; empty while it is left to review
 * @param reviewedBy         who marked it upheld; empty while it is left to review
 */
public record RecordVoid(
        @NotNull UUID voidUuid,
        @NotNull VoidKind kind,
        @NotNull Optional<UUID> caseId,
        long voidedAtEpochMs,
        @NotNull UUID voidedBy,
        @NotNull String reason,
        boolean recordsErased,
        int chargesErased,
        @NotNull Set<UUID> criminals,
        int jailingsErased,
        int playersReleased,
        long fineCentsCancelled,
        @NotNull OptionalLong reviewedAtEpochMs,
        @NotNull Optional<UUID> reviewedBy
) {

    public RecordVoid {
        criminals = Set.copyOf(criminals);
    }

    /** A void of a case that nobody has reviewed yet. */
    public RecordVoid(@NotNull UUID voidUuid, @NotNull VoidKind kind, @NotNull UUID caseId, long voidedAtEpochMs,
            @NotNull UUID voidedBy, @NotNull String reason, boolean recordsErased, int chargesErased,
            @NotNull Set<UUID> criminals, int jailingsErased, int playersReleased, long fineCentsCancelled) {
        this(voidUuid, kind, Optional.of(caseId), voidedAtEpochMs, voidedBy, reason, recordsErased, chargesErased,
                criminals, jailingsErased, playersReleased, fineCentsCancelled, OptionalLong.empty(), Optional.empty());
    }

    /** A void of a charge filed by hand, which came from no case, that nobody has reviewed yet. */
    public RecordVoid(@NotNull UUID voidUuid, @NotNull VoidKind kind, long voidedAtEpochMs,
            @NotNull UUID voidedBy, @NotNull String reason, boolean recordsErased, int chargesErased,
            @NotNull Set<UUID> criminals, int jailingsErased, int playersReleased, long fineCentsCancelled) {
        this(voidUuid, kind, Optional.empty(), voidedAtEpochMs, voidedBy, reason, recordsErased, chargesErased,
                criminals, jailingsErased, playersReleased, fineCentsCancelled, OptionalLong.empty(), Optional.empty());
    }

    /** Whether a reviewer has marked it upheld. A void that is not is left to review. */
    public boolean isUpheld() {
        return reviewedAtEpochMs.isPresent();
    }

    /** The row this void is stored as. */
    public @NotNull RecordVoidEntity toRow() {
        return new RecordVoidEntity(voidUuid, kind.name(), caseId.orElse(null), voidedAtEpochMs, voidedBy, reason,
                recordsErased, jailingsErased, playersReleased, fineCentsCancelled,
                reviewedAtEpochMs.isPresent() ? Long.valueOf(reviewedAtEpochMs.getAsLong()) : null,
                reviewedBy.orElse(null));
    }

    /**
     * The void a stored row holds.
     *
     * @param holders the charge holders of any voids; only this void's are counted
     */
    public static @NotNull RecordVoid fromRow(@NotNull RecordVoidEntity row, @NotNull List<VoidChargeHolderEntity> holders) {
        List<VoidChargeHolderEntity> own = holders.stream()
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
            @NotNull List<RecordVoidEntity> rows,
            @NotNull List<VoidChargeHolderEntity> holders
    ) {
        Map<UUID, List<VoidChargeHolderEntity>> byVoid = new HashMap<>();
        for (VoidChargeHolderEntity holder : holders) {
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
                chargesErased, criminals, jailingsErased, playersReleased, fineCentsCancelled, OptionalLong.of(at), Optional.of(by));
    }

    private static @NotNull RecordVoid fromOwnHolders(@NotNull RecordVoidEntity row, @NotNull List<VoidChargeHolderEntity> own) {
        Set<UUID> criminals = new HashSet<>();
        for (VoidChargeHolderEntity holder : own) {
            criminals.add(holder.criminalUniqueIdentifier());
        }
        Long reviewedAt = row.reviewedAtEpochMs();
        return new RecordVoid(row.voidUuid(), VoidKind.valueOf(row.voidKind()),
                Optional.ofNullable(row.investigationUniqueIdentifier()), row.voidedAtEpochMs(),
                row.voidedByUniqueIdentifier(), row.reason(), row.recordsErased(), own.size(), criminals,
                row.jailingsErased(), row.playersReleased(), row.fineCentsCancelled(),
                reviewedAt == null ? OptionalLong.empty() : OptionalLong.of(reviewedAt),
                Optional.ofNullable(row.reviewedByUniqueIdentifier()));
    }
}
