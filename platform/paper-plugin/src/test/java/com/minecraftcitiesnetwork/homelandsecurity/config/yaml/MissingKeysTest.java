package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;


/**
 * Which keys are missing - and, as importantly, which are not.
 */
class MissingKeysTest {

    private static final String SHIPPED = """
            sound: 'block.bell.use'
            worlds: [world]
            display:
              title: '<red>Alarm'
              stay-ticks: 40
            """;

    @Test
    @DisplayName("a blank value and an empty list are the operator's settings, not gaps")
    void blankAndEmptyAreNotMissing() throws Exception {
        // Configurate's mergeFrom fills any node it considers empty, and it considers '' and [] empty.
        // Merged with it, every sound an operator switched off would be switched back on at boot.
        var live = ConfigYaml.parse("sound: ''\nworlds: []\ndisplay:\n  title: ''\n  stay-ticks: 0\n");

        Assertions.assertThat(MissingKeys.find(live, ConfigYaml.parse(SHIPPED))).isEmpty();
    }

    @Test
    void anAbsentKeyIsMissing() throws Exception {
        var live = ConfigYaml.parse("sound: 'x'\nworlds: []\ndisplay:\n  title: 'y'\n");

        Assertions.assertThat(MissingKeys.find(live, ConfigYaml.parse(SHIPPED))).containsExactly(List.of("display", "stay-ticks"));
    }

    @Test
    @DisplayName("an absent section is reported once, not once per key inside it")
    void anAbsentSectionIsReportedOnce() throws Exception {
        var live = ConfigYaml.parse("sound: 'x'\nworlds: []\n");

        Assertions.assertThat(MissingKeys.find(live, ConfigYaml.parse(SHIPPED))).containsExactly(List.of("display"));
    }

    @Test
    void anEmptyFileIsMissingEverything() throws Exception {
        Assertions.assertThat(MissingKeys.find(ConfigYaml.parse(""), ConfigYaml.parse(SHIPPED)))
                .containsExactly(List.of("sound"), List.of("worlds"), List.of("display"));
    }
}
