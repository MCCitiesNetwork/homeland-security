package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One row of {@code WantedLevelHistory}: an auditable change to a criminal's wanted level,
 * with who made it, why, and the case it came from, if any.
 *
 * @param sentenceMinutes minutes this charge adds to a sentence. Null on a charge filed before
 *                        charges carried time, and on every entry that is not a charge
 * @param removesChangeUuid the charge this entry removes, or null when it removes none
 * @param fineCents       cents this charge is fined when the player is jailed for it. Null on a
 *                        charge filed before charges carried a fine, which costs nothing, and on
 *                        every entry that is not a charge
 * @param judgedWindowMs  the window the rule that judged this point had, in milliseconds. Null,
 *                        with the two below, on an entry no rule judged and on a point filed
 *                        before the rule was kept
 * @param judgedShare     the share of a fair share that rule charged at
 * @param judgedDefendOthers whether stepping in for somebody else counted as defence under it
 * @param judgedStepInGraceMs the step-in grace of that rule, in milliseconds. Null on a point stored before V14,
 *                        which is judged with the grace as it stands
 * @param victimUniqueIdentifier the victim an officer named on a point filed by hand, or null
 */
public record WantedLevelHistoryEntity(
        @NotNull UUID changeUuid,
        @NotNull UUID criminalUniqueIdentifier,
        long changedAtEpochMs,
        int previousWantedLevel,
        int newWantedLevel,
        @Nullable String actorIdentifier,
        @Nullable String reason,
        @Nullable UUID investigationUniqueIdentifier,
        @Nullable String metadata,
        @Nullable Integer sentenceMinutes,
        @Nullable UUID removesChangeUuid,
        @Nullable Long fineCents,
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
