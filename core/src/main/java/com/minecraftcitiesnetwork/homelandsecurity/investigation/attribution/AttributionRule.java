package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import org.jetbrains.annotations.NotNull;

/**
 * How a killing is attributed: how far back a hit still counts as part of it, how much of a fair
 * share of the damage makes somebody a party to it, and whether stepping in for somebody else counts
 * as defence.
 *
 * @param windowMs           how long before the last hit on the victim a hit still counts, and the
 *                           longest lull between two players that self-defence treats as one
 *                           exchange; zero or less takes the whole fight
 * @param fairShareFraction  the share of an even split somebody must have dealt to be named
 *                           alongside the killer; zero names everyone who landed a hit
 * @param defendOthers       whether somebody who steps in against an attacker, while the attacker is
 *                           still going at somebody else, is judged as defending that person. Off,
 *                           only defending yourself counts, and nobody is told they may step in
 */
public record AttributionRule(long windowMs, double fairShareFraction, boolean defendOthers) {

    /** Every hit that landed, whoever dealt it. What a case file shows rather than what it charges. */
    public static final @NotNull AttributionRule EVERY_HIT = new AttributionRule(0L, 0.0D, false);

    /**
     * What the shipped config says. One place, so the built-in fallback and the tests cannot
     * drift from each other the way four separate literals did.
     */
    public static final @NotNull AttributionRule DEFAULT = new AttributionRule(30_000L, 0.8D, true);

    /** The rule a wanted point was filed under, as the point kept it. */
    public static @NotNull AttributionRule of(@NotNull ChargeJudgement judgedBy) {
        return new AttributionRule(judgedBy.windowMs(), judgedBy.fairShareFraction(), judgedBy.defendOthers());
    }

    /** This rule as a wanted point keeps it, to be judged by again later. */
    public @NotNull ChargeJudgement judgement() {
        return new ChargeJudgement(windowMs, fairShareFraction, defendOthers);
    }
}
