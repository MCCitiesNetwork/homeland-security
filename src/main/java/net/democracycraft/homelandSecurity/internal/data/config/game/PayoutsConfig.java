package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.jetbrains.annotations.Nullable;

/**
 * What police work is worth, and to whom.
 * <p>
 * Every amount is floored at zero, so a negative in the file cannot turn a payout into a charge on
 * the officer. All of them default to zero, which means an operator who never opens this file pays
 * nobody anything rather than discovering a treasury draining on its own.
 *
 * @param defaultArrestGovernment The government funding an arrest that no jail region claims, or null when none is configured.
 *        <p>
 *        A last resort only: a jail that wears the flag still names its own payer, and a flag naming
 *        an account Treasury cannot find is still an error rather than a fall through to here. The
 *        fallback answers "nobody said who pays", not "the payer named does not work".
 * @param defaultSolvedCaseGovernment The government funding a solved case whose crime scene names no payer, or null when none is
 *        configured. Same last-resort rule as {@link #defaultArrestGovernment()}.
 */
@ConfigSerializable
public record PayoutsConfig(
        @Setting("enabled") boolean enabled,
        @Setting("arrest-base") double arrestBase,
        @Setting("arrest-per-wanted-point") double arrestPerWantedPoint,
        @Setting("arrest-maximum") double arrestMaximum,
        @Setting("solved-case-base") double solvedCaseBase,
        @Setting("solved-case-per-clue") double solvedCasePerClue,
        @Setting("solved-case-per-suspect") double solvedCasePerSuspect,
        @Setting("solved-case-maximum") double solvedCaseMaximum,
        @Setting("default-arrest-government") String defaultArrestGovernment,
        @Setting("default-solved-case-government") String defaultSolvedCaseGovernment
) {

    public PayoutsConfig {
        defaultArrestGovernment = named(defaultArrestGovernment);
        defaultSolvedCaseGovernment = named(defaultSolvedCaseGovernment);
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
