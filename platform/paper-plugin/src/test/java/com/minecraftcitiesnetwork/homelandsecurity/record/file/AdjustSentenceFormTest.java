package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager.SentenceAdjustment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.TimeUnit;
import org.assertj.core.api.Assertions;


/**
 * How the Adjust Sentence form reads its option and its one duration box.
 */
class AdjustSentenceFormTest {

    @Test
    @DisplayName("a typed duration and the chosen option make a change")
    void ready() {
        Assertions.assertThat(AdjustSentenceForm.check("reduce", SentenceAdjustment.ADD, "30m"))
                .isEqualTo(new AdjustSentenceForm.Ready(SentenceAdjustment.REDUCE, TimeUnit.MINUTES.toMillis(30)));
        Assertions.assertThat(AdjustSentenceForm.check("set", SentenceAdjustment.ADD, " 2h "))
                .isEqualTo(new AdjustSentenceForm.Ready(SentenceAdjustment.SET, TimeUnit.HOURS.toMillis(2)));
        Assertions.assertThat(AdjustSentenceForm.check("add", SentenceAdjustment.SET, "1d"))
                .isEqualTo(new AdjustSentenceForm.Ready(SentenceAdjustment.ADD, TimeUnit.DAYS.toMillis(1)));
    }

    @Test
    @DisplayName("an option id that is not one keeps the option the form showed")
    void unknownOption() {
        Assertions.assertThat(AdjustSentenceForm.check("double", SentenceAdjustment.REDUCE, "10m"))
                .isEqualTo(new AdjustSentenceForm.Ready(SentenceAdjustment.REDUCE, TimeUnit.MINUTES.toMillis(10)));
        Assertions.assertThat(AdjustSentenceForm.check("", SentenceAdjustment.SET, "10m"))
                .isEqualTo(new AdjustSentenceForm.Ready(SentenceAdjustment.SET, TimeUnit.MINUTES.toMillis(10)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "soon", "30", "0m", "-5m"})
    @DisplayName("a box that is not a length of time above zero is refused")
    void refused(String typed) {
        Assertions.assertThat(AdjustSentenceForm.check("add", SentenceAdjustment.ADD, typed))
                .isInstanceOf(AdjustSentenceForm.Refused.class);
    }

    @Test
    @DisplayName("each adjustment's option id reads back as it")
    void ids() {
        for (SentenceAdjustment adjustment : SentenceAdjustment.values()) {
            Assertions.assertThat(AdjustSentenceForm.adjustmentFromId(AdjustSentenceForm.idOf(adjustment))).contains(adjustment);
        }
        Assertions.assertThat(AdjustSentenceForm.idOf(SentenceAdjustment.REDUCE)).isEqualTo("reduce");
    }
}
