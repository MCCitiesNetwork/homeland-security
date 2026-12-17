package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;

class HazardRulesTest {

    @Test
    @DisplayName("the shipped numbers, in ticks")
    void theShippedNumbers() {
        HazardRule rule = HazardRules.from(config(5, 1.0D, 10));

        Assertions.assertThat(rule).isEqualTo(HazardRule.DEFAULT);
        Assertions.assertThat(rule.windowTicks()).isEqualTo(100L);
        Assertions.assertThat(rule.startTicks()).isEqualTo(20L);
        Assertions.assertThat(rule.maxFlightTicks()).isEqualTo(200L);
        Assertions.assertThat(rule.enabled()).isTrue();
    }

    @Test
    @DisplayName("part of a second is a real setting")
    void partOfASecondIsKept() {
        Assertions.assertThat(HazardRules.from(config(5, 0.5D, 10)).startTicks()).isEqualTo(10L);
    }

    @Test
    @DisplayName("a window of zero switches the rule off, and so does a negative one")
    void zeroSwitchesTheRuleOff() {
        Assertions.assertThat(HazardRules.from(config(0, 1.0D, 10)).enabled()).isFalse();
        Assertions.assertThat(HazardRules.from(config(-3, 1.0D, 10)).enabled()).isFalse();
    }

    @Test
    @DisplayName("a start or a flight of zero reads as the built-in, not as never")
    void zeroElsewhereReadsAsTheBuiltIn() {
        HazardRule rule = HazardRules.from(config(5, 0.0D, 0));

        Assertions.assertThat(rule.startTicks()).isEqualTo(HazardRule.DEFAULT.startTicks());
        Assertions.assertThat(rule.maxFlightTicks()).isEqualTo(HazardRule.DEFAULT.maxFlightTicks());
    }

    @Test
    @DisplayName("a config that has not loaded reads as the shipped defaults")
    void anAbsentConfigReadsAsTheShippedDefaults() {
        Assertions.assertThat(HazardRules.from(() -> null)).isEqualTo(HazardRule.DEFAULT);
        Assertions.assertThat(HazardRules.from(() -> {
            throw new IllegalStateException("not initialized yet");
        })).isEqualTo(HazardRule.DEFAULT);
    }

    @Test
    @DisplayName("a config that throws when its values are read still reads as the shipped defaults")
    void aConfigThatThrowsOnAccessReadsAsTheShippedDefaults() {
        InvestigationLifecycleSettings broken = Mockito.mock(InvestigationLifecycleSettings.class);
        Mockito.when(broken.hazardKillWindowSeconds()).thenThrow(new IllegalStateException("not initialized yet"));

        Assertions.assertThat(HazardRules.from(() -> broken)).isEqualTo(HazardRule.DEFAULT);
    }

    private static InvestigationLifecycleSettings config(int windowSeconds, double startSeconds, int maxFlightSeconds) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 10, windowSeconds, startSeconds, maxFlightSeconds, true);
    }
}
