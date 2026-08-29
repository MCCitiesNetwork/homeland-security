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

    @ConfigValue(fieldName = "investigation-expiration-minutes", comment = "Number of minutes after which an open investigation expires and is automatically closed. Set to -1 to disable expiration.")
    private final int investigationExpirationMinutes;

    @ConfigValue(fieldName = "max-active-investigations-per-detective", comment = "Maximum number of investigations a detective can have active simultaneously. Set to -1 for unlimited.")
    private final int maxActiveInvestigationsPerDetective;

    @ConfigValue(fieldName = "investigation-idle-timeout-hours", comment = "Number of hours of inactivity before an investigation is considered stale. Set to -1 to disable idle timeout.")
    private final int investigationIdleTimeoutHours;

    @ConfigValue(fieldName = "wanted-level-per-solved-case", comment = "Wanted levels added to every perpetrator when an investigation they are part of is solved. Awarded once per case. Set to 0 to disable.")
    private final int wantedLevelPerSolvedCase;

    @ConfigValue(fieldName = "fight-inactivity-timeout-seconds", comment = "Seconds without a hit after which a fight is treated as over, so a later attack starts a fresh one instead of joining it. Fights only leave memory when somebody dies, so without this one that ended with everybody alive would keep absorbing attacks forever. Zero or missing uses the built-in 120.")
    private final int fightInactivityTimeoutSeconds;

    public InvestigationLifecycleConfig(
            int investigationExpirationMinutes,
            int maxActiveInvestigationsPerDetective,
            int investigationIdleTimeoutHours,
            int wantedLevelPerSolvedCase,
            int fightInactivityTimeoutSeconds
    ) {
        this.investigationExpirationMinutes = investigationExpirationMinutes;
        this.maxActiveInvestigationsPerDetective = maxActiveInvestigationsPerDetective;
        this.investigationIdleTimeoutHours = investigationIdleTimeoutHours;
        this.wantedLevelPerSolvedCase = wantedLevelPerSolvedCase;
        this.fightInactivityTimeoutSeconds = fightInactivityTimeoutSeconds;
    }

    public InvestigationLifecycleConfig(@NotNull GeneratedInvestigationLifecycleConfig generated) {
        this(
                generated.getInvestigationExpirationMinutes(),
                generated.getMaxActiveInvestigationsPerDetective(),
                generated.getInvestigationIdleTimeoutHours(),
                generated.getWantedLevelPerSolvedCase(),
                generated.getFightInactivityTimeoutSeconds()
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

