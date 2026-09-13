package net.democracycraft.homelandSecurity.internal.data.config.yaml;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Adding a key to an operator's file without disturbing a byte of what they already have.
 */
class YamlKeyInserterTest {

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
    @DisplayName("a missing key arrives with its comment, and everything already there is untouched")
    void aMissingKeyArrivesWithItsComment() {
        String live = """
                # My own note about the alarm.
                alarm-seconds: 90
                alarm-sound: ''
                worlds:
                - arena
                display:
                  title: '<gold>Custom'
                  stay-ticks: 20
                """;

        String patched = YamlKeyInserter.insert(live, SHIPPED, List.of());
        assertThat(patched).isEqualTo(live);

        String withShipped = SHIPPED.replace("alarm-seconds: 30\n", "alarm-seconds: 30\n\n# Brand new in this version.\nvolume: 0.5\n");
        String added = YamlKeyInserter.insert(live, withShipped, List.of(List.of("volume")));

        assertThat(added).startsWith(live);
        assertThat(added.substring(live.length())).isEqualTo("\n# Brand new in this version.\nvolume: 0.5\n");
    }

    @Test
    @DisplayName("a missing nested key goes at the end of its section, indented to match the section")
    void aNestedKeyIsIndentedToItsSection() {
        String live = """
                display:
                    title: '<gold>Custom'
                other: 1
                """;

        String patched = YamlKeyInserter.insert(live, SHIPPED, List.of(List.of("display", "stay-ticks")));

        assertThat(patched).isEqualTo("""
                display:
                    title: '<gold>Custom'
                    # How long the title stays, in ticks.
                    stay-ticks: 40
                other: 1
                """);
    }

    @Test
    @DisplayName("a whole missing section is copied as one block, children and comments included")
    void aWholeSectionIsCopied() {
        String patched = YamlKeyInserter.insert("alarm-seconds: 90\n", SHIPPED, List.of(List.of("display")));

        assertThat(patched).isEqualTo("""
                alarm-seconds: 90

                display:
                  # The title shown.
                  title: '<red>Alarm'
                  # How long the title stays, in ticks.
                  stay-ticks: 40
                """);
    }

    @Test
    void aListWrittenAtTheSameIndentIsCopiedWhole() {
        String patched = YamlKeyInserter.insert("alarm-seconds: 90\n", SHIPPED, List.of(List.of("worlds")));

        assertThat(patched).endsWith("""
                # Where the alarm is heard.
                worlds:
                - world
                - world_nether
                """);
    }

    @Test
    @DisplayName("running it twice adds nothing the second time")
    void itIsIdempotent() {
        String once = YamlKeyInserter.insert("alarm-seconds: 90\n", SHIPPED, List.of(List.of("alarm-sound")));
        String twice = YamlKeyInserter.insert(once, SHIPPED, List.of(List.of("alarm-sound")));

        assertThat(twice).isEqualTo(once);
    }

    @Test
    @DisplayName("a key written with nothing after it counts as present, so it is never added a second time")
    void aBareKeyIsPresent() {
        assertThat(YamlKeyInserter.contains("alarm-sound:\nalarm-seconds: 1\n", List.of("alarm-sound"))).isTrue();
        assertThat(YamlKeyInserter.contains("display:\n  title:\n", List.of("display", "title"))).isTrue();
        assertThat(YamlKeyInserter.contains("display:\n  title: x\n", List.of("display", "stay-ticks"))).isFalse();
    }

    @Test
    @DisplayName("a parent written on one line cannot take a child line, so it is refused rather than broken")
    void anInlineParentIsRefused() {
        assertThatThrownBy(() -> YamlKeyInserter.insert("display: {}\n", SHIPPED, List.of(List.of("display", "title"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("written on one line");
    }

    @Test
    void quotedKeysAreFound() {
        String messages = """
                performance:
                  'on': 'Performance mode on.'
                """;
        assertThat(YamlKeyInserter.contains(messages, List.of("performance", "on"))).isTrue();
    }

    @Test
    void windowsLineEndingsAreKept() {
        String patched = YamlKeyInserter.insert("alarm-seconds: 90\r\n", SHIPPED, List.of(List.of("alarm-sound")));

        assertThat(patched).isEqualTo("alarm-seconds: 90\r\n\r\n# The sound played when it starts. Leave empty to disable.\r\nalarm-sound: 'block.bell.use'\r\n");
    }

    @Test
    @DisplayName("the comment above a key is what the admin inspector shows as its description")
    void theCommentAboveAKeyIsItsDescription() {
        assertThat(YamlKeyInserter.commentFor(SHIPPED, "alarm-sound")).isEqualTo("The sound played when it starts. Leave empty to disable.");
        assertThat(YamlKeyInserter.commentFor(SHIPPED, "display")).isEmpty();
        assertThat(YamlKeyInserter.commentFor(SHIPPED, "absent")).isEmpty();
    }
}
