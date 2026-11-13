package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code record_voids}: a case or a charge DHS voided, who did it, why, and what it
 * cost the players it named. Written once, when the void is made. Changed later only to note that its
 * records were erased, and when a reviewer marks it upheld.
 *
 * @param voidKind                      {@code CASE} or {@code CHARGE}
 * @param investigationUniqueIdentifier the case voided, or the case a voided charge came from. Null
 *                                      only for a charge filed outside a case
 * @param recordsErased                 whether the charges the void names have been taken off the
 *                                      players' records yet
 * @param jailingsErased                how many jailings the void took off records
 * @param playersReleased               how many players it let out of jail
 * @param fineCentsCancelled            the unpaid fines it cancelled, in cents
 * @param reviewedAtEpochMs             when a reviewer marked it upheld, or null while it is left to
 *                                      review
 * @param reviewedByUniqueIdentifier    who marked it upheld, or null while it is left to review
 */
public record RecordVoidRow(
        @NotNull UUID voidUuid,
        @NotNull String voidKind,
        @Nullable UUID investigationUniqueIdentifier,
        long voidedAtEpochMs,
        @NotNull UUID voidedByUniqueIdentifier,
        @NotNull String reason,
        boolean recordsErased,
        int jailingsErased,
        int playersReleased,
        long fineCentsCancelled,
        @Nullable Long reviewedAtEpochMs,
        @Nullable UUID reviewedByUniqueIdentifier
) {
}
