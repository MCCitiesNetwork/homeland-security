package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * What police work is worth, and to whom.
 * <p>
 * Every amount is floored at zero, so a negative in the file cannot turn a payout into a charge on
 * the officer. All of them default to zero, which means an operator who never opens this file pays
 * nobody anything rather than discovering a treasury draining on its own.
 */
@Configurable(name = "GeneratedPayoutsConfig")
public class PayoutsConfig {

    @ConfigValue(fieldName = "enabled", comment = "Master switch. Off means no payout is ever attempted, whatever the amounts below say.")
    private final boolean enabled;

    @ConfigValue(fieldName = "arrest-base", comment = "Paid to the officer for any arrest, before the wanted-level part.")
    private final double arrestBase;

    @ConfigValue(fieldName = "arrest-per-wanted-point", comment = "Added per point of the target's wanted level at the moment of the arrest, so bringing in someone dangerous pays more than a drunk.")
    private final double arrestPerWantedPoint;

    @ConfigValue(fieldName = "arrest-maximum", comment = "Ceiling on a single arrest payout. 0 or less means no ceiling.")
    private final double arrestMaximum;

    @ConfigValue(fieldName = "solved-case-base", comment = "Paid to each detective on a case that closes as SOLVED, before the per-clue and per-suspect parts.")
    private final double solvedCaseBase;

    @ConfigValue(fieldName = "solved-case-per-clue", comment = "Added per clue recovered in the case, so a scene worked thoroughly pays more than one glanced at.")
    private final double solvedCasePerClue;

    @ConfigValue(fieldName = "solved-case-per-suspect", comment = "Added per suspect named in the case.")
    private final double solvedCasePerSuspect;

    @ConfigValue(fieldName = "solved-case-maximum", comment = "Ceiling on a single detective's payout for one case. 0 or less means no ceiling.")
    private final double solvedCaseMaximum;

    @ConfigValue(fieldName = "default-arrest-government", comment = "Funds an arrest when the jail the prisoner was booked into names no paying government. Same two forms as the region flag: a Treasury account id (a number), or the UUID owning a government account. Empty means no fallback - an arrest at an unflagged jail pays nobody, which is the behaviour without this key.")
    private final String defaultArrestGovernment;

    @ConfigValue(fieldName = "default-solved-case-government", comment = "Funds a solved case when the region the body was found in names no paying government - a murder in the wilderness, or in a town that never flagged itself. Same forms as default-arrest-government. Empty means no fallback.")
    private final String defaultSolvedCaseGovernment;

    public PayoutsConfig(
            boolean enabled,
            double arrestBase,
            double arrestPerWantedPoint,
            double arrestMaximum,
            double solvedCaseBase,
            double solvedCasePerClue,
            double solvedCasePerSuspect,
            double solvedCaseMaximum,
            @Nullable String defaultArrestGovernment,
            @Nullable String defaultSolvedCaseGovernment
    ) {
        this.enabled = enabled;
        this.arrestBase = arrestBase;
        this.arrestPerWantedPoint = arrestPerWantedPoint;
        this.arrestMaximum = arrestMaximum;
        this.solvedCaseBase = solvedCaseBase;
        this.solvedCasePerClue = solvedCasePerClue;
        this.solvedCasePerSuspect = solvedCasePerSuspect;
        this.solvedCaseMaximum = solvedCaseMaximum;
        this.defaultArrestGovernment = named(defaultArrestGovernment);
        this.defaultSolvedCaseGovernment = named(defaultSolvedCaseGovernment);
    }

    public PayoutsConfig(@NotNull GeneratedPayoutsConfig generated) {
        this(
                generated.isEnabled(),
                generated.getArrestBase(),
                generated.getArrestPerWantedPoint(),
                generated.getArrestMaximum(),
                generated.getSolvedCaseBase(),
                generated.getSolvedCasePerClue(),
                generated.getSolvedCasePerSuspect(),
                generated.getSolvedCaseMaximum(),
                generated.getDefaultArrestGovernment(),
                generated.getDefaultSolvedCaseGovernment()
        );
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * What an arrest is worth.
     *
     * @param wantedLevel the target's wanted level as they were taken in
     * @return the amount owed to the arresting officer, never negative
     */
    public double forArrest(int wantedLevel) {
        return capped(
                atLeastZero(arrestBase) + atLeastZero(arrestPerWantedPoint) * Math.max(0, wantedLevel),
                arrestMaximum);
    }

    /**
     * What a solved case is worth, to each detective who held it.
     *
     * @param clueCount    clues recovered in the case
     * @param suspectCount suspects named in the case
     * @return the amount owed to one detective, never negative
     */
    public double forSolvedCase(int clueCount, int suspectCount) {
        return capped(
                atLeastZero(solvedCaseBase)
                        + atLeastZero(solvedCasePerClue) * Math.max(0, clueCount)
                        + atLeastZero(solvedCasePerSuspect) * Math.max(0, suspectCount),
                solvedCaseMaximum);
    }

    /**
     * The government funding an arrest that no jail region claims, or null when none is configured.
     * <p>
     * A last resort only: a jail that wears the flag still names its own payer, and a flag naming
     * an account Treasury cannot find is still an error rather than a fall through to here. The
     * fallback answers "nobody said who pays", not "the payer named does not work".
     */
    public @Nullable String getDefaultArrestGovernment() {
        return defaultArrestGovernment;
    }

    /**
     * The government funding a solved case whose crime scene names no payer, or null when none is
     * configured. Same last-resort rule as {@link #getDefaultArrestGovernment()}.
     */
    public @Nullable String getDefaultSolvedCaseGovernment() {
        return defaultSolvedCaseGovernment;
    }

    /**
     * A configured government, or null when the key is absent or blank. Passed through as written
     * otherwise - what the value means is the payout service's to decide, exactly as for the flag.
     */
    private static @Nullable String named(@Nullable String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }

    /** A ceiling of zero or less is no ceiling, the same way the width clamps read elsewhere. */
    private static double capped(double amount, double maximum) {
        return maximum > 0 ? Math.min(amount, maximum) : amount;
    }

    private static double atLeastZero(double value) {
        return Math.max(0, value);
    }
}
