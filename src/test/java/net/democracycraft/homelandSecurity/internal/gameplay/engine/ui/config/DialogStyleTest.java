package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigMapping;
import net.democracycraft.homelandSecurity.internal.data.config.yaml.ConfigYaml;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.CommentedConfigurationNode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class DialogStyleTest {

    private static final Path SHIPPED_FILE = Path.of("src/main/resources/game-config/menu-config/dialog-style.yml");

    private final ComponentLogger logger = mock(ComponentLogger.class);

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
                refusal -> fail("the shipped file refuses its own value: " + refusal));
        assertThat(read).isEqualTo(DialogStyles.shipped());
    }

    @Test
    @DisplayName("each colour names the key and the value the file ships with")
    void eachColourNamesItsShippedValue() throws Exception {
        CommentedConfigurationNode node = shippedNode();
        for (StyleColour which : StyleColour.values()) {
            assertThat(node.node(which.key()).getString()).as(which.name()).isEqualTo(which.shipped());
            assertThat(which.configured(DialogStyles.shipped())).as(which.name()).isEqualTo(which.shipped());
        }
    }

    @Test
    @DisplayName("reads each colour and size as written")
    void readsEachColour() {
        DialogStyle style = new DialogStyle(DialogStyles.shipped(), logger);
        assertThat(style.colour(StyleColour.AREA)).isEqualTo(TextColor.color(0x00AAFF));
        assertThat(style.colour(StyleColour.KEY)).isEqualTo(TextColor.color(0xFFD98C));
        assertThat(style.colour(StyleColour.SUCCESS)).isEqualTo(TextColor.color(0x44E06A));
        assertThat(style.buttonWidth()).isEqualTo(300);
        assertThat(style.bodyWidth()).isEqualTo(300);
        assertThat(style.listPageSize()).isEqualTo(7);
        verify(logger, never()).warn(any(Component.class));
    }

    @Test
    @DisplayName("binds the page numbers into the paging text")
    void bindsThePageNumbers() {
        DialogStyle style = new DialogStyle(DialogStyles.shipped(), logger);
        assertThat(plain(style.pageInfo(2, 9))).isEqualTo("Page 2 of 9");
        assertThat(plain(style.pageInputLabel(9))).isEqualTo("Go to page (1-9)");
        assertThat(plain(style.badPageStatus(9))).isEqualTo("Go to page: type a number from 1 to 9.");
        assertThat(plain(style.previousPageLabel())).isEqualTo("« Previous");
        assertThat(plain(style.applyLabel())).isEqualTo("Show");
    }

    @Test
    @DisplayName("refuses a malformed colour, uses the shipped one, and names the fix")
    void refusesAMalformedColour() throws Exception {
        DialogStyle style = new DialogStyle(shippedWith("open-colour", "blue"), logger);
        assertThat(style.colour(StyleColour.AREA)).isEqualTo(TextColor.color(0x00AAFF));
        verify(logger).warn(argThat((Component message) -> plain(message).contains("open-colour")
                && plain(message).contains("blue")
                && plain(message).contains("Write a hex colour like #00AAFF")));
    }

    @Test
    @DisplayName("refuses a colour without its hash or with the wrong number of digits")
    void refusesNearMissColours() throws Exception {
        assertThat(new DialogStyle(shippedWith("open-colour", "00AAFF"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x00AAFF));
        assertThat(new DialogStyle(shippedWith("open-colour", "#0AF"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x00AAFF));
    }

    @Test
    @DisplayName("accepts lower-case hex")
    void acceptsLowerCaseHex() throws Exception {
        assertThat(new DialogStyle(shippedWith("open-colour", "#12ab3c"), logger).colour(StyleColour.AREA))
                .isEqualTo(TextColor.color(0x12AB3C));
    }

    @Test
    @DisplayName("refuses a blank label and uses the shipped one")
    void refusesABlankLabel() throws Exception {
        DialogStyle style = new DialogStyle(shippedWith("next-page-label", "  "), logger);
        assertThat(plain(style.nextPageLabel())).isEqualTo("Next »");
        verify(logger).warn(argThat((Component message) -> plain(message).contains("next-page-label")
                && plain(message).contains("Write the text to show")));
    }

    @Test
    @DisplayName("refuses a width outside 1 to 1024 and a page size below 1, and uses the shipped ones")
    void refusesABadWidth() throws Exception {
        DialogStyle wide = new DialogStyle(shippedWith("button-width", 5000), logger);
        assertThat(wide.buttonWidth()).isEqualTo(300);
        verify(logger).warn(argThat((Component message) -> plain(message).contains("button-width")
                && plain(message).contains("5000")
                && plain(message).contains("Write a width from 1 to 1024")));

        assertThat(new DialogStyle(shippedWith("body-width", 0), logger).bodyWidth()).isEqualTo(300);
        assertThat(new DialogStyle(shippedWith("list-page-size", 0), logger).listPageSize()).isEqualTo(7);
        verify(logger).warn(argThat((Component message) -> plain(message).contains("list-page-size")));
    }

    @Test
    @DisplayName("falls back to exactly the values the shipped file holds")
    void fallbacksMatchTheShippedFile() {
        DialogStyleSettings broken = new DialogStyleSettings(0, 2000, -1,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        DialogStyle fallback = new DialogStyle(broken, logger);
        DialogStyle shipped = DialogStyles.style();

        for (StyleColour which : StyleColour.values()) {
            assertThat(fallback.colour(which)).as(which.name()).isEqualTo(shipped.colour(which));
        }
        assertThat(fallback.buttonWidth()).isEqualTo(shipped.buttonWidth());
        assertThat(fallback.bodyWidth()).isEqualTo(shipped.bodyWidth());
        assertThat(fallback.listPageSize()).isEqualTo(shipped.listPageSize());
        assertThat(fallback.closeLabel()).isEqualTo(shipped.closeLabel());
        assertThat(fallback.cancelLabel()).isEqualTo(shipped.cancelLabel());
        assertThat(fallback.backLabelPrefix()).isEqualTo(shipped.backLabelPrefix());
        assertThat(fallback.previousPageLabel()).isEqualTo(shipped.previousPageLabel());
        assertThat(fallback.nextPageLabel()).isEqualTo(shipped.nextPageLabel());
        assertThat(fallback.applyLabel()).isEqualTo(shipped.applyLabel());
        assertThat(fallback.pageInfo(2, 3)).isEqualTo(shipped.pageInfo(2, 3));
        assertThat(fallback.pageInputLabel(3)).isEqualTo(shipped.pageInputLabel(3));
        assertThat(fallback.badPageStatus(3)).isEqualTo(shipped.badPageStatus(3));
        assertThat(fallback.loadingTitle()).isEqualTo(shipped.loadingTitle());
        assertThat(fallback.loadingText()).isEqualTo(shipped.loadingText());
        assertThat(fallback.loadFailedStatus()).isEqualTo(shipped.loadFailedStatus());
        assertThat(fallback.actionFailedStatus()).isEqualTo(shipped.actionFailedStatus());
        assertThat(fallback.notReadyStatus()).isEqualTo(shipped.notReadyStatus());
        assertThat(fallback.caseGoneStatus()).isEqualTo(shipped.caseGoneStatus());
    }
}
