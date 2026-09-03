package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;

/**
 * Configuration for investigation lifecycle management.
 * <p>
 * Defines parameters for investigation expiration and detective workload limits.
 */
@Configurable(name = "GeneratedInvestigationLifecycleConfig")
public class InvestigationLifecycleConfig {

    /** Used when {@code fight-inactivity-timeout-seconds} is missing or not positive. */
    private static final int DEFAULT_FIGHT_INACTIVITY_SECONDS = 120;
    private static final int DEFAULT_DEATH_ATTRIBUTION_WINDOW_SECONDS = 30;
    private static final double DEFAULT_BLAME_FAIR_SHARE_FRACTION = 0.8D;

    /** Used when {@code fight-max-distance-blocks} is missing. */
    private static final int DEFAULT_FIGHT_MAX_DISTANCE_BLOCKS = 100;

    @ConfigValue(fieldName = "investigation-expiration-minutes", comment = "Number of minutes after which an open investigation expires and is automatically closed. Set to -1 to disable expiration. NOTE: nothing reads this yet - the detective inactivity settings in investigation-progress.yml are what currently retire a stale case.")
    private final int investigationExpirationMinutes;

    @ConfigValue(fieldName = "max-active-investigations-per-detective", comment = "Maximum number of investigations a detective can have active simultaneously. Set to -1 for unlimited.")
    private final int maxActiveInvestigationsPerDetective;

    @ConfigValue(fieldName = "investigation-idle-timeout-hours", comment = "Number of hours of inactivity before an investigation is considered stale. Set to -1 to disable idle timeout.")
    private final int investigationIdleTimeoutHours;

    @ConfigValue(fieldName = "wanted-level-per-solved-case", comment = "Wanted levels added to every perpetrator when an investigation they are part of is solved. Awarded once per case. Set to 0 to disable.")
    private final int wantedLevelPerSolvedCase;

    @ConfigValue(fieldName = "wanted-award-reason", comment = "Reason filed against a wanted point awarded for a solved case. Placeholder: %case%. Stored on the record as written here, so it is what the point reads as forever after - 'Murder of Steve' rather than a description of the paperwork that produced it.")
    private final String wantedAwardReason;

    @ConfigValue(fieldName = "fight-inactivity-timeout-seconds", comment = "Seconds without a hit after which a fight is treated as over, so a later attack starts a fresh one instead of joining it. Fights only leave memory when somebody dies, so without this one that ended with everybody alive would keep absorbing attacks forever. Zero or missing uses the built-in 120.")
    private final int fightInactivityTimeoutSeconds;

    @ConfigValue(fieldName = "death-attribution-window-seconds", comment = "Seconds before a death within which a hit still counts as part of it. A hit older than this had nothing to do with how they died: someone punched, wandered off, and the victim walked into a cactus twenty minutes later. Distinct from fight-inactivity-timeout-seconds, which asks whether the brawl is still going rather than whether this hit killed this person - a brawl the victim left can stay alive around them for hours. Zero or missing uses the built-in 30.")
    private final int deathAttributionWindowSeconds;

    @ConfigValue(fieldName = "blame-fair-share-fraction", comment = "How much of a fair share of the damage somebody must have dealt to be charged alongside the killer, where a fair share is the player damage done to the victim in that window divided by the number of players who dealt it. 0.8 means 80% of what they would have done had everyone hit equally. Measured as a share rather than a fixed amount so it does not fall apart as the group grows - eight people killing somebody together are an eighth each, and any fixed bar excuses all of them. 1.0 charges only those at or above average, which splits a near-equal mob on rounding, and 0 charges everyone who landed a hit. Negative or missing uses the built-in 0.8.")
    private final double blameFairShareFraction;

    @ConfigValue(fieldName = "disable-projectile-misses", comment = "Set true to stop arrows and thrown items that hit nobody from being recorded at all. A miss is normally worth keeping: it is what puts a stray arrow at the scene as evidence, and it is filed against whoever it landed near. A miss can no longer make anyone a suspect, and it is now only credited to someone within six blocks of where the arrow came down. Turn this on to keep misses out of case files entirely. A projectile that actually hits somebody is recorded in full either way.")
    private final boolean disableProjectileMisses;

    @ConfigValue(fieldName = "fight-max-distance-blocks", comment = "How far (in blocks) a hit may be from a fight's last hit and still count as part of that fight. Being in a fight is contagious - it spreads to whoever you hit next - so without a limit a brawl travels the map on the people leaving it, and a murder at the far end is investigated as part of it. Measured from the last hit rather than from where the fight started, so a running battle stays one fight. -1 disables the limit; zero or missing uses the built-in 100.")
    private final int fightMaxDistanceBlocks;

    public InvestigationLifecycleConfig(
            int investigationExpirationMinutes,
            int maxActiveInvestigationsPerDetective,
            int investigationIdleTimeoutHours,
            int wantedLevelPerSolvedCase,
            @NotNull String wantedAwardReason,
            int fightInactivityTimeoutSeconds,
            int fightMaxDistanceBlocks,
            int deathAttributionWindowSeconds,
            double blameFairShareFraction,
            boolean disableProjectileMisses
    ) {
        this.investigationExpirationMinutes = investigationExpirationMinutes;
        this.maxActiveInvestigationsPerDetective = maxActiveInvestigationsPerDetective;
        this.investigationIdleTimeoutHours = investigationIdleTimeoutHours;
        this.wantedLevelPerSolvedCase = wantedLevelPerSolvedCase;
        this.wantedAwardReason = wantedAwardReason;
        this.fightInactivityTimeoutSeconds = fightInactivityTimeoutSeconds;
        this.fightMaxDistanceBlocks = fightMaxDistanceBlocks;
        this.deathAttributionWindowSeconds = deathAttributionWindowSeconds;
        this.blameFairShareFraction = blameFairShareFraction;
        this.disableProjectileMisses = disableProjectileMisses;
    }

    public InvestigationLifecycleConfig(@NotNull GeneratedInvestigationLifecycleConfig generated) {
        this(
                generated.getInvestigationExpirationMinutes(),
                generated.getMaxActiveInvestigationsPerDetective(),
                generated.getInvestigationIdleTimeoutHours(),
                generated.getWantedLevelPerSolvedCase(),
                generated.getWantedAwardReason(),
                generated.getFightInactivityTimeoutSeconds(),
                generated.getFightMaxDistanceBlocks(),
                generated.getDeathAttributionWindowSeconds(),
                generated.getBlameFairShareFraction(),
                generated.isDisableProjectileMisses()
        );
    }

    /**
     * Gets the number of minutes after which an investigation expires.
     *
     * @return the expiration period in minutes, or -1 if disabled
     */
    public int getInvestigationExpirationMinutes() {
        return investigationExpirationMinutes;
    }

    /**
     * Gets the maximum number of active investigations a detective can have.
     *
     * @return the maximum count, or -1 for unlimited
     */
    public int getMaxActiveInvestigationsPerDetective() {
        return maxActiveInvestigationsPerDetective;
    }

    /**
     * Gets the idle timeout period for investigations.
     *
     * @return the idle timeout in hours, or -1 if disabled
     */
    public int getInvestigationIdleTimeoutHours() {
        return investigationIdleTimeoutHours;
    }

    /**
     * Gets the wanted levels awarded to each perpetrator when a case they are part of is solved.
     * A missing key loads as 0, which disables the award.
     *
     * @return the wanted level award per solved case, 0 or less meaning disabled
     */
    /**
     * The reason a solved-case wanted point is filed under, with the case named.
     */
    public @NotNull String getWantedAwardReason(@NotNull String caseName) {
        String template = wantedAwardReason == null || wantedAwardReason.isBlank()
                ? "%case%" : wantedAwardReason;
        return template.replace("%case%", caseName);
    }

    public int getWantedLevelPerSolvedCase() {
        return wantedLevelPerSolvedCase;
    }

    /**
     * Gets how long a fight may go without a hit before a later attack starts a new one instead of
     * joining it.
     * <p>
     * Floors to the built-in default rather than honoring zero: a missing key reads as zero, and a
     * zero window would make every fight stale the instant it starts, so each hit of the same brawl
     * would land in its own fight and a murder would be investigated with a single attack.
     *
     * @return the window in seconds, never zero or negative
     */
    public int getFightInactivityTimeoutSeconds() {
        return fightInactivityTimeoutSeconds > 0 ? fightInactivityTimeoutSeconds : DEFAULT_FIGHT_INACTIVITY_SECONDS;
    }

    /**
     * How far from its last hit a fight may reach to claim the next one.
     * <p>
     * A missing key reads as zero, which takes the built-in default rather than the literal value:
     * a zero radius would put every hit of the same brawl in its own fight and leave a murder with
     * a single attack to investigate. A negative value is honoured as written and turns the limit
     * off, which is how it behaved before the limit existed.
     *
     * @return the radius in blocks, or negative for no limit
     */
    public int getFightMaxDistanceBlocks() {
        return fightMaxDistanceBlocks == 0 ? DEFAULT_FIGHT_MAX_DISTANCE_BLOCKS : fightMaxDistanceBlocks;
    }

    /**
     * How long before a death a hit still counts as part of it.
     *
     * @return the window in seconds, never zero or negative
     */
    public int getDeathAttributionWindowSeconds() {
        return deathAttributionWindowSeconds > 0 ? deathAttributionWindowSeconds : DEFAULT_DEATH_ATTRIBUTION_WINDOW_SECONDS;
    }

    /**
     * What fraction of a fair share of the damage makes somebody a party to a killing they did not
     * land the final blow of.
     *
     * <p>
     * Only a negative value reads as unset. Zero is a real setting - no bar at all, so everyone who
     * landed a hit is charged - and it is the one the arithmetic already spells, so it must not be
     * quietly rewritten into the default.
     *
     * @return the fraction, never negative
     */
    public double getBlameFairShareFraction() {
        return blameFairShareFraction < 0.0D ? DEFAULT_BLAME_FAIR_SHARE_FRACTION : blameFairShareFraction;
    }

    /**
     * Whether a projectile that hit nobody is recorded as an attack against whoever it landed near.
     * <p>
     * Gates the recording only. A projectile that actually hits somebody is recorded in full either
     * way, weapon and flight distance included, because that path never asks who the miss was near.
     *
     * @return true while misses are recorded, which is the default
     */
    public boolean areProjectileMissesEnabled() {
        return !disableProjectileMisses;
    }

    /**
     * Checks if investigation expiration is enabled.
     *
     * @return true if expiration is enabled (days >= 0)
     */
    public boolean isExpirationEnabled() {
        return investigationExpirationMinutes >= 0;
    }

    /**
     * Checks if detective workload limit is enabled.
     *
     * @return true if limit is enabled (max > 0)
     */
    public boolean isWorkloadLimitEnabled() {
        return maxActiveInvestigationsPerDetective > 0;
    }

    /**
     * Checks if idle timeout is enabled.
     *
     * @return true if idle timeout is enabled (hours >= 0)
     */
    public boolean isIdleTimeoutEnabled() {
        return investigationIdleTimeoutHours >= 0;
    }
}

