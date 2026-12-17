package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One charge a void took off a record, kept so the void can be reviewed and the charge filed again.
 *
 * @param changeUuid      the erased charge's own id
 * @param criminal        whose record it was on
 * @param caseId          the case it came from; empty for a charge filed by hand
 * @param filedAtEpochMs  when it was first filed
 * @param wantedPoints    the wanted points it added
 * @param sentenceMinutes its time; empty for a charge filed before charges had one
 * @param fineCents       its fine in cents; zero for none
 * @param reason          its reason, as the officer wrote it; empty when it had none
 * @param victim          the victim an officer named on it
 * @param judgedBy        the rule it was judged by; empty when none was recorded
 */
public record VoidedCharge(
        @NotNull UUID changeUuid,
        @NotNull UUID criminal,
        @NotNull Optional<UUID> caseId,
        long filedAtEpochMs,
        int wantedPoints,
        @NotNull OptionalInt sentenceMinutes,
        long fineCents,
        @NotNull Optional<String> reason,
        @NotNull Optional<UUID> victim,
        @NotNull Optional<ChargeJudgement> judgedBy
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
                charge.reason(),
                charge.victimUniqueIdentifier(),
                charge.judgedBy());
    }

    /** The row this charge is stored as under the given void. No fine is stored as null. */
    public @NotNull RecordVoidChargeEntity toRow(@NotNull UUID voidUuid) {
        return new RecordVoidChargeEntity(changeUuid, voidUuid, criminal, caseId.orElse(null), filedAtEpochMs, wantedPoints,
                sentenceMinutes.isPresent() ? Integer.valueOf(sentenceMinutes.getAsInt()) : null,
                fineCents > 0L ? fineCents : null, reason.orElse(null),
                judgedBy.map(ChargeJudgement::windowMs).orElse(null),
                judgedBy.map(ChargeJudgement::fairShareFraction).orElse(null),
                judgedBy.map(ChargeJudgement::defendOthers).orElse(null),
                judgedBy.map(ChargeJudgement::stepInGraceMs).filter(OptionalLong::isPresent).map(OptionalLong::getAsLong)
                        .orElse(null),
                victim.orElse(null));
    }

    /** The charge a stored row holds. */
    public static @NotNull VoidedCharge fromRow(@NotNull RecordVoidChargeEntity row) {
        Long fine = row.fineCents();
        Integer minutes = row.sentenceMinutes();
        return new VoidedCharge(row.changeUuid(), row.criminalUniqueIdentifier(),
                Optional.ofNullable(row.investigationUniqueIdentifier()), row.changedAtEpochMs(), row.wantedPoints(),
                minutes == null ? OptionalInt.empty() : OptionalInt.of(minutes), fine == null ? 0L : fine,
                Optional.ofNullable(row.reason()), Optional.ofNullable(row.victimUniqueIdentifier()), row.judgement());
    }
}
