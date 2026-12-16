package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class InvestigationProgressSettingsTest {

    private static final int BRUSH_TOTAL = 100;
    private static final int ANALYZE_TOTAL = 100;

    private static InvestigationProgressSettings config() {
        return new InvestigationProgressSettings(
                0, 10, 20, 30, 40, 50, 60,
                25, BRUSH_TOTAL, ANALYZE_TOTAL,
                24, 48, 300);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
    @DisplayName("brushing every clue always reaches the configured total")
    void brushingEveryClueReachesTheTotal(int clueCount) {
        // The defect this pins: 100 split three ways paid 33 each, so a detective who brushed
        // everything sat on 99 and a section gated at 100 never opened. No error, no message - the
        // progress bar just stopped one point short.
        int perClue = config().calculateClueBrushAward(clueCount);

        Assertions.assertThat(perClue * clueCount)
                .as("%d clues at %d points each", clueCount, perClue)
                .isGreaterThanOrEqualTo(BRUSH_TOTAL);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
    @DisplayName("analyzing every clue always reaches the configured total")
    void analyzingEveryClueReachesTheTotal(int clueCount) {
        int perClue = config().calculateAnalyzeEvidenceAward(clueCount);

        Assertions.assertThat(perClue * clueCount)
                .as("%d clues at %d points each", clueCount, perClue)
                .isGreaterThanOrEqualTo(ANALYZE_TOTAL);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12})
    @DisplayName("and never overpays by more than one point per clue")
    void overshootIsBoundedByOnePointPerClue(int clueCount) {
        // Rounding up is only defensible while the overshoot stays small.
        int perClue = config().calculateClueBrushAward(clueCount);

        Assertions.assertThat(perClue * clueCount - BRUSH_TOTAL)
                .as("%d clues at %d points each", clueCount, perClue)
                .isBetween(0, clueCount - 1);
    }

    @Test
    void zeroCluesDoesNotDivideByZero() {
        Assertions.assertThat(config().calculateClueBrushAward(0)).isZero();
        Assertions.assertThat(config().calculateAnalyzeEvidenceAward(0)).isZero();
    }

    @Test
    void aNegativeCountPaysNothing() {
        Assertions.assertThat(config().calculateClueBrushAward(-1)).isZero();
        Assertions.assertThat(config().calculateAnalyzeEvidenceAward(-1)).isZero();
    }

    @Test
    @DisplayName("the real shipped config reaches its own solve-case threshold")
    void oneClueIsWorthTheWholeAward() {
        Assertions.assertThat(config().calculateClueBrushAward(1)).isEqualTo(BRUSH_TOTAL);
    }
}
