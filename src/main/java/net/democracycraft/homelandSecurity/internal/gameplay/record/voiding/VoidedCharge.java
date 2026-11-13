package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.RecordVoidChargeRow;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One charge a void took off a record, kept so the void can be reviewed and the charge filed again.
 *
 * @param changeUuid      the erased charge's own id
 * @param criminal        whose record it was on
 * @param caseId          the case it came from, or null for a charge filed by hand
 * @param filedAtEpochMs  when it was first filed
 * @param wantedPoints    the wanted points it added
 * @param sentenceMinutes its time, or null for a charge filed before charges had one
 * @param fineCents       its fine in cents; zero for none
 * @param reason          its reason, as the officer wrote it
 */
public record VoidedCharge(
        @NotNull UUID changeUuid,
        @NotNull UUID criminal,
        @Nullable UUID caseId,
        long filedAtEpochMs,
        int wantedPoints,
        @Nullable Integer sentenceMinutes,
        long fineCents,
        @Nullable String reason
) {

    /** A copy of a charge the eraser is about to take off. */
    public static @NotNull VoidedCharge of(@NotNull WantedLevelHistoryEntryDto charge) {
        return new VoidedCharge(
                charge.changeUuid(),
                charge.criminalUniqueIdentifier(),
                charge.investigationUniqueIdentifier(),
                charge.changedAtEpochMs(),
                charge.newWantedLevel() - charge.previousWantedLevel(),
                charge.sentenceMinutes(),
                WantedChargeLedger.fineCentsOf(charge),
                charge.reason());
    }

    /** The row this charge is stored as under the given void. No fine is stored as null. */
    public @NotNull RecordVoidChargeRow toRow(@NotNull UUID voidUuid) {
        return new RecordVoidChargeRow(changeUuid, voidUuid, criminal, caseId, filedAtEpochMs, wantedPoints,
                sentenceMinutes, fineCents > 0L ? fineCents : null, reason);
    }

    /** The charge a stored row holds. */
    public static @NotNull VoidedCharge fromRow(@NotNull RecordVoidChargeRow row) {
        Long fine = row.fineCents();
        return new VoidedCharge(row.changeUuid(), row.criminalUniqueIdentifier(),
                row.investigationUniqueIdentifier(), row.changedAtEpochMs(), row.wantedPoints(),
                row.sentenceMinutes(), fine == null ? 0L : fine, row.reason());
    }
}
