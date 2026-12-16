package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager.SentenceAdjustment;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What an adjustment leaves: the one rule the jail applies and the command reports.
 */
class SentenceArithmeticTest {

    @Test
    @DisplayName("adding, taking off and setting leave exactly the time the arithmetic says, never below zero")
    void appliedTo() {
        Assertions.assertThat(SentenceArithmetic.appliedTo(SentenceAdjustment.ADD, 900_000L, 120_000L)).isEqualTo(1_020_000L);
        Assertions.assertThat(SentenceArithmetic.appliedTo(SentenceAdjustment.REDUCE, 900_000L, 120_000L)).isEqualTo(780_000L);
        Assertions.assertThat(SentenceArithmetic.appliedTo(SentenceAdjustment.REDUCE, 60_000L, 120_000L)).isZero();
        Assertions.assertThat(SentenceArithmetic.appliedTo(SentenceAdjustment.SET, 900_000L, 120_000L)).isEqualTo(120_000L);
    }
}
