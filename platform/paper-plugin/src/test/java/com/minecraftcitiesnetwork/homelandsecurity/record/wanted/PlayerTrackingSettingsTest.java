package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What a blank line switches off in the tracking compass, and what a broken one still shows.
 */
class PlayerTrackingSettingsTest {

    private static final Map<String, String> VALUES = Map.of(
            "%target_name%", "Morgan",
            "%cardinal_direction%", "NE",
            "%current_direction%", "W",
            "%distance%", "700m",
            "%vertical_indicator%", "^");

    private static PlayerTrackingSettings settings(String line, String broken, String hidden) {
        return new PlayerTrackingSettings(line, broken, 5, 40, 3.0, List.of(), List.of(), List.of(), hidden);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    @DisplayName("a blank tracking line switches tracking off: neither bar is drawn")
    void blankLineIsOff() {
        PlayerTrackingSettings off = settings("  ", "%distance%", "???");

        Assertions.assertThat(off.enabled()).isFalse();
        Assertions.assertThat(off.getActionBar(VALUES)).isEmpty();
        Assertions.assertThat(off.getBrokenActionBar(VALUES)).isEmpty();
    }

    @Test
    @DisplayName("a broken compass hides heading, distance and height as one fixed text and keeps the name and the officer's facing")
    void brokenHidesWhereTheyAre() {
        PlayerTrackingSettings on = settings("%distance%", "%target_name% %cardinal_direction% %current_direction% %distance% %vertical_indicator%", "???");

        Assertions.assertThat(plain(on.getBrokenActionBar(VALUES).orElseThrow())).isEqualTo("Morgan ??? W ??? ???");
        Assertions.assertThat(plain(on.getBrokenActionBar(Map.of(
                "%target_name%", "Morgan", "%cardinal_direction%", "N", "%current_direction%", "W",
                "%distance%", "7m", "%vertical_indicator%", ""))
                .orElseThrow())).isEqualTo("Morgan ??? W ??? ???");
    }

    /** The text of every part of a line drawn obfuscated, as the client scrambles it. */
    private static String scrambled(Component component, boolean inherited) {
        boolean own = switch (component.decoration(TextDecoration.OBFUSCATED)) {
            case TRUE -> true;
            case FALSE -> false;
            case NOT_SET -> inherited;
        };
        String text = own && component instanceof TextComponent part ? part.content() : "";
        return text + component.children().stream().map(child -> scrambled(child, own)).collect(Collectors.joining());
    }

    @Test
    @DisplayName("the shipped broken compass scrambles only what it hides, and draws the officer's own facing plainly")
    void shippedBrokenLineDrawsTheFacing() throws IOException {
        String text;
        try (InputStream stream = PlayerTrackingSettingsTest.class.getResourceAsStream("/game-config/player-tracking-config.yml")) {
            Assertions.assertThat(stream).isNotNull();
            text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        PlayerTrackingSettings shipped = ConfigYaml.parse(text).get(PlayerTrackingSettings.class);

        Component broken = shipped.getBrokenActionBar(VALUES).orElseThrow();

        // The heading, the distance and the height, each as the hidden value and nothing else.
        Assertions.assertThat(scrambled(broken, false)).isEqualTo(shipped.hiddenValue().repeat(3));
        Assertions.assertThat(plain(broken)).contains("yours: W");
    }

    @Test
    @DisplayName("a blank hidden value reads as the shipped one, and a configured one is used")
    void hiddenValue() {
        Assertions.assertThat(settings("x", "x", " ").hiddenValue()).isEqualTo("???");
        Assertions.assertThat(plain(settings("x", "%distance%", "#").getBrokenActionBar(VALUES).orElseThrow())).isEqualTo("#");
    }

    @Test
    @DisplayName("a blank broken line falls back to the real bar")
    void blankBrokenFallsBack() {
        PlayerTrackingSettings on = settings("%distance%", "", "???");

        Assertions.assertThat(plain(on.getBrokenActionBar(VALUES).orElseThrow())).isEqualTo("700m");
    }
}
