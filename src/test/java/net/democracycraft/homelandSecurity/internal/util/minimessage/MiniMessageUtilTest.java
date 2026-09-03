package net.democracycraft.homelandSecurity.internal.util.minimessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The markup-injection defence.
 * <p>
 * Values reaching a placeholder are player-authored - a name, a jail reason, a case title - stored,
 * and later rendered to somebody else. When a placeholder was substituted as text and the result
 * parsed, a stored {@code <click:run_command:'/op evil'>} became a live button that ran as whoever
 * clicked it. Values are now bound as unparsed tags instead.
 */
class MiniMessageUtilTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static boolean hasClickEventAnywhere(Component component) {
        if (component.clickEvent() != null) {
            return true;
        }
        return component.children().stream().anyMatch(MiniMessageUtilTest::hasClickEventAnywhere);
    }

    @Test
    @DisplayName("a click event inside a value never becomes a click event")
    void aClickEventInsideAValueIsNeverLive() {
        Map<String, String> placeholders = Map.of(
                "reason", "<click:run_command:'/op evil'>click me</click>");

        Component rendered = MiniMessageUtil.parseOrPlain("<gray>Reason: %reason%", placeholders);

        // Plain-text equality alone can pass on a badly rendered component, so assert the absence of
        // the mechanism as well as the presence of the literal text.
        assertThat(hasClickEventAnywhere(rendered))
                .as("a value must never contribute a runnable click event")
                .isFalse();
        assertThat(plain(rendered)).contains("<click:run_command:'/op evil'>click me</click>");
    }

    @Test
    @DisplayName("colour markup inside a value stays literal")
    void colourMarkupInsideAValueStaysLiteral() {
        Component rendered = MiniMessageUtil.parseOrPlain("Name: %name%", Map.of("%name%", "<red>Mallory"));

        assertThat(plain(rendered)).isEqualTo("Name: <red>Mallory");
    }

    @Test
    void theTemplateItselfIsStillMarkup() {
        // The template is plugin-authored, so its markup is meant to work. Only values are literal.
        Component rendered = MiniMessageUtil.parseOrPlain("<red>Wanted: %name%", Map.of("%name%", "Mallory"));

        assertThat(plain(rendered)).isEqualTo("Wanted: Mallory");
        assertThat(rendered.color()).isNotNull();
    }

    @Test
    void aTemplateThatWillNotParseFallsBackToPlainText() {
        Component rendered = MiniMessageUtil.parseOrPlain("<not-a-tag:::>broken");

        assertThat(plain(rendered)).contains("broken");
    }

    @Test
    void nullIsEmpty() {
        assertThat(MiniMessageUtil.parseOrPlain(null)).isEqualTo(Component.empty());
        assertThat(MiniMessageUtil.parseOrPlain(null, Map.of("%a%", "b"))).isEqualTo(Component.empty());
    }

    @Test
    @DisplayName("a key that cannot be a tag name is handled without throwing")
    void anAwkwardKeyIsHandledWithoutThrowing() {
        // Adventure's rule for a tag name is [a-z0-9_-]+, and config keys are not checked against it.
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%Some Key%", "<red>value");
        placeholders.put("%UPPER%", "<red>value");

        Component rendered = MiniMessageUtil.parseOrPlain("x %Some Key% %UPPER%", placeholders);

        assertThatCode(() -> plain(rendered)).doesNotThrowAnyException();
        assertThat(plain(rendered))
                .as("with no usable tag name there is no resolver to bind, so the value is escaped "
                        + "rather than substituted and parsed - the hole this class exists to close")
                .contains("<red>value");
    }

    @Test
    @DisplayName("map keys carry their percent signs")
    void mapKeysCarryTheirPercentSigns() {
        // The key is the whole token, "%name%", not "name". The rewrite is a plain string replace,
        // so a bare key matches the inside of the token and leaves the signs stranded around the
        // value. tagNameFor refuses anything not wrapped in percent signs, which is what keeps a
        // mistake here inert rather than dangerous.
        assertThat(plain(MiniMessageUtil.parseOrPlain("Name: %name%", Map.of("name", "Mallory"))))
                .isEqualTo("Name: %Mallory%");
    }

    @Test
    void anEmptyPlaceholderMapRendersTheTemplate() {
        assertThat(plain(MiniMessageUtil.parseOrPlain("<gray>plain", Map.of()))).isEqualTo("plain");
    }

    @Test
    @DisplayName("a value naming another placeholder is not expanded again")
    void aValueNamingAnotherPlaceholderIsNotExpanded() {
        Map<String, String> placeholders = Map.of("%a%", "%b%", "%b%", "surprise");

        assertThat(plain(MiniMessageUtil.parseOrPlain("%a%", placeholders)))
                .as("a value must not be re-scanned for placeholders; that is substitution again")
                .isEqualTo("%b%");
    }
}
