package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

/**
 * How a killing is attributed: how far back a hit still counts as part of it, and how much of a
 * fair share of the damage makes somebody a party to it.
 *
 * @param windowMs           how long before the last hit on the victim a hit still counts, and the
 *                           longest lull between two players that self-defence treats as one
 *                           exchange; zero or less takes the whole fight
 * @param fairShareFraction  the share of an even split somebody must have dealt to be named
 *                           alongside the killer; zero names everyone who landed a hit
 */
public record AttributionRule(long windowMs, double fairShareFraction) {

    /** Every hit that landed, whoever dealt it. What a case file shows rather than what it charges. */
    public static final AttributionRule EVERY_HIT = new AttributionRule(0L, 0.0D);

    /**
     * What the shipped config says. One place, so the built-in fallback and the tests cannot
     * drift from each other the way four separate literals did.
     */
    public static final AttributionRule DEFAULT = new AttributionRule(30_000L, 0.8D);
}
