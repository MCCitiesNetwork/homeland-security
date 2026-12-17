package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.assertj.core.api.Assertions;


/** Turning the five configured numbers into the rule that decides who a miss is credited to. */
class ShotIntentRulesTest {

    @Test
    void theConfiguredNumbersReachTheRule() {
        ShotIntentRule rule = ShotIntentRules.from(config(2.5D, 0.5D, 4, 32, 512));

        Assertions.assertThat(rule).isEqualTo(new ShotIntentRule(2.5D, 0.5D, 4, 32, 512));
    }

    @Test
    @DisplayName("a number left at zero reads as the shipped default, not as zero")
    void zeroReadsAsTheDefault() {
        Assertions.assertThat(ShotIntentRules.from(config(0.0D, 0.0D, 0, 0, 0))).isEqualTo(ShotIntentRule.DEFAULT);
    }

    @Test
    @DisplayName("a config that has not loaded reads as the shipped defaults")
    void anAbsentConfigReadsAsTheShippedDefaults() {
        Assertions.assertThat(ShotIntentRules.from(() -> null)).isEqualTo(ShotIntentRule.DEFAULT);
        Assertions.assertThat(ShotIntentRules.from(() -> {
            throw new IllegalStateException("not initialized yet");
        })).isEqualTo(ShotIntentRule.DEFAULT);
    }

    @Test
    @DisplayName("a config that throws when its values are read still reads as the shipped defaults")
    void aConfigThatThrowsOnAccessReadsAsTheShippedDefaults() {
        InvestigationLifecycleSettings broken = Mockito.mock(InvestigationLifecycleSettings.class);
        Mockito.when(broken.nearMissRadiusBlocks()).thenThrow(new IllegalStateException("not initialized yet"));

        Assertions.assertThat(ShotIntentRules.from(() -> broken)).isEqualTo(ShotIntentRule.DEFAULT);
    }

    private static InvestigationLifecycleSettings config(double radius, double muzzle,
                                                       int cooldown, int perTick, int queue) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                radius, muzzle, cooldown, perTick, queue, 32.0D, true, 10, 5, 1.0D, 10, true);
    }
}
