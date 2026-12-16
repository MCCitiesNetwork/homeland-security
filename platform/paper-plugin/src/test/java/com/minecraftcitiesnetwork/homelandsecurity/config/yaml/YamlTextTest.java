package com.minecraftcitiesnetwork.homelandsecurity.config.yaml;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;


/**
 * Reading an operator's file as text: which keys are written, and the comment above each.
 */
class YamlTextTest {

    private static final String SHIPPED = """
            # How long the alarm lasts, in seconds.
            alarm-seconds: 30

            # The sound played when it starts. Leave empty to disable.
            alarm-sound: 'block.bell.use'
            # Where the alarm is heard.
            worlds:
            - world
            - world_nether
            display:
              # The title shown.
              title: '<red>Alarm'
              # How long the title stays, in ticks.
              stay-ticks: 40
            """;

    @Test
    @DisplayName("a key written with nothing after it counts as present, so it is never added a second time")
    void aBareKeyIsPresent() {
        Assertions.assertThat(YamlText.contains("alarm-sound:\nalarm-seconds: 1\n", List.of("alarm-sound"))).isTrue();
        Assertions.assertThat(YamlText.contains("display:\n  title:\n", List.of("display", "title"))).isTrue();
        Assertions.assertThat(YamlText.contains("display:\n  title: x\n", List.of("display", "stay-ticks"))).isFalse();
    }

    @Test
    @DisplayName("a quoted key is found")
    void quotedKeysAreFound() {
        String messages = """
                performance:
                  'on': 'Performance mode on.'
                """;
        Assertions.assertThat(YamlText.contains(messages, List.of("performance", "on"))).isTrue();
    }

    @Test
    @DisplayName("the comment above a key is what the admin inspector shows as its description")
    void theCommentAboveAKeyIsItsDescription() {
        Assertions.assertThat(YamlText.commentFor(SHIPPED, "alarm-sound")).isEqualTo("The sound played when it starts. Leave empty to disable.");
        Assertions.assertThat(YamlText.commentFor(SHIPPED, "display")).isEmpty();
        Assertions.assertThat(YamlText.commentFor(SHIPPED, "absent")).isEmpty();
    }

    @Test
    @DisplayName("a file saved with a byte-order mark still has its first key")
    void aByteOrderMarkHidesNoKey() {
        String text = "\uFEFFalarm-sound:\nalarm-seconds: 30\n";

        Assertions.assertThat(YamlText.contains(text, List.of("alarm-sound"))).isTrue();
        Assertions.assertThat(YamlText.keyPaths(text)).containsExactly(List.of("alarm-sound"), List.of("alarm-seconds"));
    }
}
