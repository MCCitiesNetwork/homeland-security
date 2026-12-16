package com.minecraftcitiesnetwork.homelandsecurity.api.record;

/**
 * The rule a wanted point for a solved case was judged by, kept on the point.
 * <p>
 * A server tunes these, so the rule in force today is not the rule every point was filed under.
 * Kept so that a point can be judged again later by the rule that put it there.
 *
 * @param windowMs          how far back a hit counted toward the death, in milliseconds
 * @param fairShareFraction how much of a fair share of the damage somebody had to deal to be charged
 * @param defendOthers      whether stepping in for somebody else counted as defence
 */
public record ChargeJudgement(long windowMs, double fairShareFraction, boolean defendOthers) {
}
