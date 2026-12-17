package com.minecraftcitiesnetwork.homelandsecurity.dialog;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigMapping;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Modules;


class DialogStyleTest {

    private static final Path SHIPPED_FILE = Modules.plugin().resolve("src/main/resources/game-config/menu-config/dialog-style.yml");

    private final Loggers.Recorded recorded = Loggers.recording();
    private final Logger logger = recorded.logger();

    private static String plain(Component message) {
        return PlainTextComponentSerializer.plainText().serialize(message);
    }

    private static CommentedConfigurationNode shippedNode() throws Exception {
        return ConfigYaml.parse(Files.readString(SHIPPED_FILE, StandardCharsets.UTF_8));
    }

    /** The shipped settings with one key set to {@code value}. */
    private static DialogStyleSettings shippedWith(String key, Object value) throws Exception {
        CommentedConfigurationNode shipped = shippedNode();
        CommentedConfigurationNode changed = shipped.copy();
        changed.node(key).set(value);
        return ConfigMapping.read(changed, shipped, DialogStyleSettings.class, SHIPPED_FILE.toString(), _ -> { });
    }

    @Test
    @DisplayName("the shipped file reads into the fixture's settings")
    void theShippedFileMatchesTheFixture() throws Exception {
        CommentedConfigurationNode node = shippedNode();
        DialogStyleSettings read = ConfigMapping.read(node, node.copy(), DialogStyleSettings.class, SHIPPED_FILE.toString(),
                refusal -> Assertions.fail("the shipped file refuses its own value: " + refusal));
        Assertions.assertThat(read).isEqualTo(DialogStyles.shipped());
    }

    @Test
    @DisplayName("each colour names the key and the value the file ships with")
    void eachColourNamesItsShippedValue() throws Exception {
        CommentedConfigurationNode node = shippedNode();
        for (StyleColour which : StyleColour.values()) {
            Assertions.assertThat(node.node(which.key()).getString()).as(which.name()).isEqualTo(which.shipped());
            Assertions.assertThat(which.configured(DialogStyles.shipped())).as(which.name()).contains(which.shipped());
        }
    }

    @Test
    @DisplayName("reads each colour and size as written")
    void readsEachColour() {
        DialogStyle style = new DialogStyle(DialogStyles.shipped(), logger);
        Assertions.assertThat(style.colour(StyleColour.AREA)).isEqualTo(TextColor.color(0x00AAFF));
        Assertions.assertThat(style.colour(StyleColour.KEY)).isEqualTo(TextColor.color(0xFFD98C));
        Assertions.assertThat(style.colour(StyleColour.SUCCESS)).isEqualTo(TextColor.color(0x44E06A));
        Assertions.assertThat(style.buttonWidth()).isEqualTo(200);
        Assertions.assertThat(style.bodyWidth()).isEqualTo(300);
        Assertions.assertThat(style.listPageSize()).isEqualTo(7);
        Assertions.assertThat(recorded.messages(Level.WARNING)).isEmpty();
    }

    @Test
    @DisplayName("binds the page numbers into the paging text")
    void bindsThePageNumbers() {
        DialogStyle style = new DialogStyle(DialogStyles.shipped(), logger);
        Assertions.assertThat(plain(style.pageInfo(2, 9))).isEqualTo("Page 2 of 9");
        Assertions.assertThat(plain(style.pageInputLabel(9))).isEqualTo("Go to page (1-9)");
        Assertions.assertThat(plain(style.badPageStatus(9))).isEqualTo("Go to page: type a number from 1 to 9.");
        Assertions.assertThat(plain(style.previousPageLabel())).isEqualTo("« Previous");
        Assertions.assertThat(plain(style.applyLabel())).isEqualTo("Show");
    }

    @Test
    @DisplayName("refuses a malformed colour, uses the shipped one, and names the fix")
    void refusesAMalformedColour() throws Exception {
        DialogStyle style = new DialogStyle(shippedWith("open-colour", "blue"), logger);
        Assertions.assertThat(style.colour(StyleColour.AREA)).isEqualTo(TextColor.color(0x00AAFF));
        Assertions.assertThat(recorded.messages(Level.WARNING)).singleElement().matches(message -> message.contains("open-colour")
                && message.contains("blue")
                && message.contains("Write a hex colour like #00AAFF"));
    }

    @Test
    @DisplayName("refuses a colour without its hash or with the wrong number of digits")
    void refusesNearMissColours() throws Exception {
        Assertions.assertThat(new DialogStyle(shippedWith("open-colour", "00AAFF"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x00AAFF));
        Assertions.assertThat(new DialogStyle(shippedWith("open-colour", "#0AF"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x00AAFF));
    }

    @Test
    @DisplayName("accepts lower-case hex")
    void acceptsLowerCaseHex() throws Exception {
        Assertions.assertThat(new DialogStyle(shippedWith("open-colour", "#12ab3c"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x12AB3C));
    }

    @Test
    @DisplayName("refuses a blank label and uses the shipped one")
    void refusesABlankLabel() throws Exception {
        DialogStyle style = new DialogStyle(shippedWith("next-page-label", "  "), logger);
        Assertions.assertThat(plain(style.nextPageLabel())).isEqualTo("Next »");
        Assertions.assertThat(recorded.messages(Level.WARNING)).singleElement().matches(message -> message.contains("next-page-label")
                && message.contains("Write the text to show"));
    }

    @Test
    @DisplayName("refuses a width outside 1 to 1024 and a page size below 1, and uses the shipped ones")
    void refusesABadWidth() throws Exception {
        DialogStyle wide = new DialogStyle(shippedWith("button-width-px", 5000), logger);
        Assertions.assertThat(wide.buttonWidth()).isEqualTo(200);
        Assertions.assertThat(recorded.messages(Level.WARNING)).singleElement().matches(message -> message.contains("button-width-px")
                && message.contains("5000")
                && message.contains("Write a width from 1 to 1024"));

        Assertions.assertThat(new DialogStyle(shippedWith("body-width", 0), logger).bodyWidth()).isEqualTo(300);
        Assertions.assertThat(new DialogStyle(shippedWith("list-page-size", 0), logger).listPageSize()).isEqualTo(7);
        Assertions.assertThat(recorded.messages(Level.WARNING)).anyMatch(message -> message.contains("list-page-size"));
    }

    @Test
    @DisplayName("a label or a colour left blank is refused, and the shipped one is used")
    void refusesABlankLabelAndColour() {
        DialogStyleSettings missing = new DialogStyleSettings(200, 300, 7,
                "", "", "", "", "", "", "", "", "", "", "", "", "", "",
                "", "", "", "", "", "", "", "", "", "", "", "", "", "");
        DialogStyle style = new DialogStyle(missing, logger);

        Assertions.assertThat(plain(style.nextPageLabel())).isEqualTo("Next »");
        Assertions.assertThat(style.colour(StyleColour.AREA)).isEqualTo(TextColor.color(0x00AAFF));
        Assertions.assertThat(recorded.messages(Level.WARNING))
                .anyMatch(message -> message.contains("key=next-page-label") && message.contains("Write the text to show"))
                .anyMatch(message -> message.contains("key=open-colour") && message.contains("Write a hex colour like #00AAFF"));
    }

    @Test
    @DisplayName("falls back to exactly the values the shipped file holds")
    void fallbacksMatchTheShippedFile() {
        DialogStyleSettings broken = new DialogStyleSettings(0, 2000, -1,
                "", "", "", "", "", "", "", "", "", "", "", "", "", "",
                "", "", "", "", "", "", "", "", "", "", "", "", "", "");
        DialogStyle fallback = new DialogStyle(broken, logger);
        DialogStyle shipped = DialogStyles.style();

        for (StyleColour which : StyleColour.values()) {
            Assertions.assertThat(fallback.colour(which)).as(which.name()).isEqualTo(shipped.colour(which));
        }
        Assertions.assertThat(fallback.buttonWidth()).isEqualTo(shipped.buttonWidth());
        Assertions.assertThat(fallback.bodyWidth()).isEqualTo(shipped.bodyWidth());
        Assertions.assertThat(fallback.listPageSize()).isEqualTo(shipped.listPageSize());
        Assertions.assertThat(fallback.closeLabel()).isEqualTo(shipped.closeLabel());
        Assertions.assertThat(fallback.cancelLabel()).isEqualTo(shipped.cancelLabel());
        Assertions.assertThat(fallback.backLabelPrefix()).isEqualTo(shipped.backLabelPrefix());
        Assertions.assertThat(fallback.previousPageLabel()).isEqualTo(shipped.previousPageLabel());
        Assertions.assertThat(fallback.nextPageLabel()).isEqualTo(shipped.nextPageLabel());
        Assertions.assertThat(fallback.applyLabel()).isEqualTo(shipped.applyLabel());
        Assertions.assertThat(fallback.pageInfo(2, 3)).isEqualTo(shipped.pageInfo(2, 3));
        Assertions.assertThat(fallback.pageInputLabel(3)).isEqualTo(shipped.pageInputLabel(3));
        Assertions.assertThat(fallback.badPageStatus(3)).isEqualTo(shipped.badPageStatus(3));
        Assertions.assertThat(fallback.loadingTitle()).isEqualTo(shipped.loadingTitle());
        Assertions.assertThat(fallback.loadingText()).isEqualTo(shipped.loadingText());
        Assertions.assertThat(fallback.loadFailedStatus()).isEqualTo(shipped.loadFailedStatus());
        Assertions.assertThat(fallback.actionFailedStatus()).isEqualTo(shipped.actionFailedStatus());
        Assertions.assertThat(fallback.notReadyStatus()).isEqualTo(shipped.notReadyStatus());
        Assertions.assertThat(fallback.caseGoneStatus()).isEqualTo(shipped.caseGoneStatus());
    }
}
