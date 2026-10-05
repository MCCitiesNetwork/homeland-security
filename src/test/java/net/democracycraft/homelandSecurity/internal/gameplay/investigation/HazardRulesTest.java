package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HazardRulesTest {

    @Test
    @DisplayName("the shipped numbers, in ticks")
    void theShippedNumbers() {
        HazardRule rule = HazardRules.from(config(5, 1.0D, 10));

        assertThat(rule).isEqualTo(HazardRule.DEFAULT);
        assertThat(rule.windowTicks()).isEqualTo(100L);
        assertThat(rule.startTicks()).isEqualTo(20L);
        assertThat(rule.maxFlightTicks()).isEqualTo(200L);
        assertThat(rule.enabled()).isTrue();
    }

    @Test
    @DisplayName("part of a second is a real setting")
    void partOfASecondIsKept() {
        assertThat(HazardRules.from(config(5, 0.5D, 10)).startTicks()).isEqualTo(10L);
    }

    @Test
    @DisplayName("a window of zero switches the rule off, and so does a negative one")
    void zeroSwitchesTheRuleOff() {
        assertThat(HazardRules.from(config(0, 1.0D, 10)).enabled()).isFalse();
        assertThat(HazardRules.from(config(-3, 1.0D, 10)).enabled()).isFalse();
    }

    @Test
    @DisplayName("a start or a flight of zero reads as the built-in, not as never")
    void zeroElsewhereReadsAsTheBuiltIn() {
        HazardRule rule = HazardRules.from(config(5, 0.0D, 0));

        assertThat(rule.startTicks()).isEqualTo(HazardRule.DEFAULT.startTicks());
        assertThat(rule.maxFlightTicks()).isEqualTo(HazardRule.DEFAULT.maxFlightTicks());
    }

    @Test
    @DisplayName("a config that has not loaded reads as the shipped defaults")
    void anAbsentConfigReadsAsTheShippedDefaults() {
        assertThat(HazardRules.from((InvestigationLifecycleConfig) null)).isEqualTo(HazardRule.DEFAULT);
        assertThat(HazardRules.from(() -> {
            throw new IllegalStateException("not initialized yet");
        })).isEqualTo(HazardRule.DEFAULT);
    }

    private static InvestigationLifecycleConfig config(int windowSeconds, double startSeconds, int maxFlightSeconds) {
        return new InvestigationLifecycleConfig(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, false, windowSeconds, startSeconds, maxFlightSeconds);
    }
}
