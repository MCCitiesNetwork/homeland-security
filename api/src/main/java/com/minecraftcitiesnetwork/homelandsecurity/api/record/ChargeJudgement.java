package com.minecraftcitiesnetwork.homelandsecurity.api.record;

import org.jetbrains.annotations.NotNull;

import java.util.OptionalLong;

/**
 * The rule a wanted point for a solved case was judged by, kept on the point.
 * <p>
 * A server tunes these, so the rule in force today is not the rule every point was filed under.
 * Kept so that a point can be judged again later by the rule that put it there.
 *
 * @param windowMs          how far back a hit counted toward the death, in milliseconds
 * @param fairShareFraction how much of a fair share of the damage somebody had to deal to be charged
 * @param defendOthers      whether stepping in for somebody else counted as defence
 * @param stepInGraceMs     how long after the deceased killed the person somebody was told they may defend
 *                          that their first blow on the deceased still counted as stepping in, in milliseconds;
 *                          zero for none. Empty on a point filed before the grace was kept, which is judged with
 *                          the grace as it stands
 */
public record ChargeJudgement(long windowMs, double fairShareFraction, boolean defendOthers, @NotNull OptionalLong stepInGraceMs) {

    /** A judgement filed with this grace, which may be zero. */
    public ChargeJudgement(long windowMs, double fairShareFraction, boolean defendOthers, long stepInGraceMs) {
        this(windowMs, fairShareFraction, defendOthers, OptionalLong.of(stepInGraceMs));
    }

    /** A judgement with no grace kept: a point filed before the grace was kept. */
    public ChargeJudgement(long windowMs, double fairShareFraction, boolean defendOthers) {
        this(windowMs, fairShareFraction, defendOthers, OptionalLong.empty());
    }
}
