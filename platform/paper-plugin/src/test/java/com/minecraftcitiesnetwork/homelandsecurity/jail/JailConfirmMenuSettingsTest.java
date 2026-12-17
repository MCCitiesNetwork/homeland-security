package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.assertj.core.api.Assertions;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the jailing form's settings floor and how they read the reasons.
 */
class JailConfirmMenuSettingsTest {

    private static JailConfirmMenuSettings settings(int length, int lines, int height, String separator, String empty) {
        return new JailConfirmMenuSettings("JAIL", "Jail", "summary", "Send", "fugitive",
                length, lines, height, "Reason", "Time", "Time up to %max%", "bad time", "in absentia", "failed", "auto",
                separator, empty, 15);
    }

    @Test
    @DisplayName("a reason box with no length, lines or height gets the defaults")
    void floorsTheReasonBox() {
        JailConfirmMenuSettings settings = settings(0, -1, 0, " | ", "none");

        Assertions.assertThat(settings.jailingReasonInputMaxLength()).isEqualTo(JailConfirmMenuSettings.DEFAULT_REASON_MAX_LENGTH);
        Assertions.assertThat(settings.jailingReasonInputMaxLines()).isEqualTo(JailConfirmMenuSettings.DEFAULT_REASON_MAX_LINES);
        Assertions.assertThat(settings.jailingReasonInputMaxHeight()).isEqualTo(JailConfirmMenuSettings.DEFAULT_REASON_MAX_HEIGHT);
    }

    @Test
    @DisplayName("reasons are joined by the separator, or read as the empty text when there are none")
    void joinsTheReasons() {
        JailConfirmMenuSettings settings = settings(100, 4, 50, " | ", "no reports");

        Assertions.assertThat(settings.formatWantedReasons(List.of("theft", "arson"))).isEqualTo("theft | arson");
        Assertions.assertThat(settings.formatWantedReasons(List.of())).isEqualTo("no reports");
    }

    @Test
    @DisplayName("a blank separator or empty text falls back to the plain defaults")
    void blankTextsFallBack() {
        JailConfirmMenuSettings settings = settings(100, 4, 50, " ", "");

        Assertions.assertThat(settings.formatWantedReasons(List.of("theft", "arson"))).isEqualTo("theft, arson");
        Assertions.assertThat(settings.formatWantedReasons(List.of())).isEqualTo("no outstanding reports");
    }
}
