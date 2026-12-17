package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InvestigationLifecycleSettingsTest {

    private static InvestigationLifecycleSettings config(int playerMinutes, int petMinutes) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", playerMinutes, petMinutes, 0.0D, 30, 30,
                0.8D, false, 100, 1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 10, 5, 1.0D, 10, true);
    }

    @Test
    @DisplayName("a pet's death is charged the pet sentence, not a player's")
    void petCaseUsesThePetSentence() {
        // The defect this pins: every solved case filed the player sentence, so killing a pet
        // started the jail slider at 15 minutes and a surrender served 15, where the CCA sets 10.
        Assertions.assertThat(config(15, 10).sentenceMinutesForSolvedCase(true)).isEqualTo(10);
    }

    @Test
    @DisplayName("a player's death is still charged the player sentence")
    void playerCaseUsesThePlayerSentence() {
        Assertions.assertThat(config(15, 10).sentenceMinutesForSolvedCase(false)).isEqualTo(15);
    }

    @Test
    @DisplayName("a negative pet sentence reads as no time")
    void negativePetSentenceReadsAsZero() {
        Assertions.assertThat(config(15, -5).sentenceMinutesForSolvedCase(true)).isZero();
    }
}
