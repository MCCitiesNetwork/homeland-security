package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One row of {@code RecordVoidCharge}: a copy of a charge a void took off a record, kept so the
 * void can be reviewed and the charge filed again.
 *
 * @param changeUuid      the erased charge's own id, so a charge can be in one void only
 * @param sentenceMinutes the charge's time, or null for a charge filed before charges had one
 * @param fineCents       the charge's fine in cents, or null when it had none
 * @param judgedWindowMs  the rule the charge was judged by: its window. Null, with the two below,
 *                        when no rule was recorded on it
 * @param judgedShare     that rule's share
 * @param judgedDefendOthers whether stepping in counted as defence under it
 * @param judgedStepInGraceMs the step-in grace of that rule, in milliseconds. Null on a point stored before V14,
 *                        which is judged with the grace as it stands
 * @param victimUniqueIdentifier the victim an officer named on it, or null
 */
public record RecordVoidChargeEntity(
        @NotNull UUID changeUuid,
        @NotNull UUID voidUuid,
        @NotNull UUID criminalUniqueIdentifier,
        @Nullable UUID investigationUniqueIdentifier,
        long changedAtEpochMs,
        int wantedPoints,
        @Nullable Integer sentenceMinutes,
        @Nullable Long fineCents,
        @Nullable String reason,
        @Nullable Long judgedWindowMs,
        @Nullable Double judgedShare,
        @Nullable Boolean judgedDefendOthers,
        @Nullable Long judgedStepInGraceMs,
        @Nullable UUID victimUniqueIdentifier
) {

    /**
     * The rule this point was judged by, or empty when it carries none. The first three columns or
     * nothing: a point is judged by a whole rule, and a row with only some of it says nothing. The
     * columns are null on every point filed before they existed, so this is where that null stops.
     */
    public @NotNull Optional<ChargeJudgement> judgement() {
        if (judgedWindowMs == null || judgedShare == null || judgedDefendOthers == null) {
            return Optional.empty();
        }
        return Optional.of(new ChargeJudgement(judgedWindowMs, judgedShare, judgedDefendOthers,
                judgedStepInGraceMs == null ? OptionalLong.empty() : OptionalLong.of(judgedStepInGraceMs)));
    }
}
