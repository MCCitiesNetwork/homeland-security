package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;


/**
 * Turning the two configured numbers into the rule that decides who gets arrested.
 * <p>
 * Worth its own test because both readings have a trap in them: the window is written in seconds and
 * used in milliseconds, and the share has a sentinel that must not swallow a real setting.
 */
class AttributionRulesTest {

    @Test
    @DisplayName("the window is written in seconds and used in milliseconds")
    void theWindowIsConvertedToMilliseconds() {
        Assertions.assertThat(AttributionRules.from(config(30, 0.8D)).windowMs()).isEqualTo(30_000L);
    }

    @Test
    @DisplayName("zero is a real setting, not a missing one")
    void zeroMeansNoBarRatherThanTheDefault() {
        // A fraction of zero puts the bar at zero, which charges everyone who dealt any damage.
        // That is a coherent thing for an admin to ask for, and it is what the arithmetic already
        // spells, so it must not be quietly rewritten into the shipped default.
        Assertions.assertThat(AttributionRules.from(config(30, 0.0D)).fairShareFraction()).isZero();
    }

    @Test
    void aNegativeShareReadsAsUnset() {
        Assertions.assertThat(AttributionRules.from(config(30, -1.0D)).fairShareFraction())
                .isEqualTo(AttributionRule.DEFAULT.fairShareFraction());
    }

    @Test
    void aWindowOfZeroReadsAsUnset() {
        Assertions.assertThat(AttributionRules.from(config(0, 0.8D)).windowMs())
                .isEqualTo(AttributionRule.DEFAULT.windowMs());
    }

    @Test
    @DisplayName("the step-in grace is read in milliseconds, and is never longer than the window")
    void theGraceIsNoLongerThanTheWindow() {
        Assertions.assertThat(AttributionRules.from(config(30, 0.8D, 10)).stepInGraceMs()).isEqualTo(10_000L);
        Assertions.assertThat(AttributionRules.from(config(5, 0.8D, 10)).stepInGraceMs()).isEqualTo(5_000L);
        Assertions.assertThat(AttributionRules.from(config(30, 0.8D, -3)).stepInGraceMs()).isZero();
    }

    @Test
    @DisplayName("a config that has not loaded reads as the shipped defaults, not as charge-everyone")
    void anAbsentConfigReadsAsTheShippedDefaults() {
        Assertions.assertThat(AttributionRules.from(() -> null)).isEqualTo(AttributionRule.DEFAULT);
        Assertions.assertThat(AttributionRules.from(() -> {
            throw new IllegalStateException("not initialized yet");
        })).isEqualTo(AttributionRule.DEFAULT);
    }

    @Test
    @DisplayName("a config that throws when its values are read still reads as the shipped defaults")
    void aConfigThatThrowsOnAccessReadsAsTheShippedDefaults() {
        InvestigationLifecycleSettings broken = Mockito.mock(InvestigationLifecycleSettings.class);
        Mockito.when(broken.deathAttributionWindowSeconds()).thenThrow(new IllegalStateException("not initialized yet"));

        Assertions.assertThat(AttributionRules.from(() -> broken)).isEqualTo(AttributionRule.DEFAULT);
    }

    private static InvestigationLifecycleSettings config(int windowSeconds, double fairShareFraction) {
        return config(windowSeconds, fairShareFraction, 10);
    }

    private static InvestigationLifecycleSettings config(int windowSeconds, double fairShareFraction, int graceSeconds) {
        return new InvestigationLifecycleSettings(
                30,
                2,
                1,
                1,
                "%case%",
                15,
                10,
                0.0D,
                30,
                windowSeconds,
                fairShareFraction,
                false,
                100,
                1.5D,
                1.0D,
                10,
                64,
                1024,
                32.0D,
                false,
                graceSeconds,
                5,
                1.0D,
                10,
                true);
    }
}
