package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Turning the five configured numbers into the rule that decides who a miss is credited to. */
class ShotIntentRulesTest {

    @Test
    void theConfiguredNumbersReachTheRule() {
        ShotIntentRule rule = ShotIntentRules.from(config(2.5D, 0.5D, 4, 32, 512));

        assertThat(rule).isEqualTo(new ShotIntentRule(2.5D, 0.5D, 4, 32, 512));
    }

    @Test
    @DisplayName("a number left at zero reads as the shipped default, not as zero")
    void zeroReadsAsTheDefault() {
        assertThat(ShotIntentRules.from(config(0.0D, 0.0D, 0, 0, 0))).isEqualTo(ShotIntentRule.DEFAULT);
    }

    @Test
    @DisplayName("a config that has not loaded reads as the shipped defaults")
    void anAbsentConfigReadsAsTheShippedDefaults() {
        assertThat(ShotIntentRules.from((InvestigationLifecycleConfig) null)).isEqualTo(ShotIntentRule.DEFAULT);
        assertThat(ShotIntentRules.from(() -> {
            throw new IllegalStateException("not initialized yet");
        })).isEqualTo(ShotIntentRule.DEFAULT);
    }

    private static InvestigationLifecycleConfig config(double radius, double muzzle,
                                                       int cooldown, int perTick, int queue) {
        return new InvestigationLifecycleConfig(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                radius, muzzle, cooldown, perTick, queue, 32.0D, true, 5, 1.0D, 10);
    }
}
