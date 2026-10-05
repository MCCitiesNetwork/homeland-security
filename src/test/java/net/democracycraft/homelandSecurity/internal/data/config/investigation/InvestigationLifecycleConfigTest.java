package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InvestigationLifecycleConfigTest {

    private static InvestigationLifecycleConfig config(int playerMinutes, int petMinutes) {
        return new InvestigationLifecycleConfig(30, 2, 1, 1, "%case%", playerMinutes, petMinutes, 0.0D, 30, 30,
                0.8D, false, 100, 1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 5, 1.0D, 10);
    }

    @Test
    @DisplayName("a pet's death is charged the pet sentence, not a player's")
    void petCaseUsesThePetSentence() {
        // The defect this pins: every solved case filed the player sentence, so killing a pet
        // started the jail slider at 15 minutes and a surrender served 15, where the CCA sets 10.
        assertThat(config(15, 10).sentenceMinutesForSolvedCase(true)).isEqualTo(10);
    }

    @Test
    @DisplayName("a player's death is still charged the player sentence")
    void playerCaseUsesThePlayerSentence() {
        assertThat(config(15, 10).sentenceMinutesForSolvedCase(false)).isEqualTo(15);
    }

    @Test
    @DisplayName("a negative pet sentence reads as no time")
    void negativePetSentenceReadsAsZero() {
        assertThat(config(15, -5).sentenceMinutesForSolvedCase(true)).isZero();
    }
}
