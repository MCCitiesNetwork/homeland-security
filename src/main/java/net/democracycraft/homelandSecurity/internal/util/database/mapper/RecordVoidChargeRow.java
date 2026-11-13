package net.democracycraft.homelandSecurity.internal.util.database.mapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One row of {@code record_void_charges}: a copy of a charge a void took off a record, kept so the
 * void can be reviewed and the charge filed again.
 *
 * @param changeUuid      the erased charge's own id, so a charge can be in one void only
 * @param sentenceMinutes the charge's time, or null for a charge filed before charges had one
 * @param fineCents       the charge's fine in cents, or null when it had none
 */
public record RecordVoidChargeRow(
        @NotNull UUID changeUuid,
        @NotNull UUID voidUuid,
        @NotNull UUID criminalUniqueIdentifier,
        @Nullable UUID investigationUniqueIdentifier,
        long changedAtEpochMs,
        int wantedPoints,
        @Nullable Integer sentenceMinutes,
        @Nullable Long fineCents,
        @Nullable String reason
) {
}
