package com.minecraftcitiesnetwork.homelandsecurity.text;

import org.assertj.core.api.Assertions;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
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
        Assertions.assertThat(hasClickEventAnywhere(rendered))
                .as("a value must never contribute a runnable click event")
                .isFalse();
        Assertions.assertThat(plain(rendered)).contains("<click:run_command:'/op evil'>click me</click>");
    }

    @Test
    @DisplayName("colour markup inside a value stays literal")
    void colourMarkupInsideAValueStaysLiteral() {
        Component rendered = MiniMessageUtil.parseOrPlain("Name: %name%", Map.of("%name%", "<red>Mallory"));

        Assertions.assertThat(plain(rendered)).isEqualTo("Name: <red>Mallory");
    }

    @Test
    void theTemplateItselfIsStillMarkup() {
        // The template is plugin-authored, so its markup is meant to work. Only values are literal.
        Component rendered = MiniMessageUtil.parseOrPlain("<red>Wanted: %name%", Map.of("%name%", "Mallory"));

        Assertions.assertThat(plain(rendered)).isEqualTo("Wanted: Mallory");
        Assertions.assertThat(rendered.color()).isNotNull();
    }

    @Test
    void aTemplateThatWillNotParseFallsBackToPlainText() {
        Component rendered = MiniMessageUtil.parseOrPlain("<not-a-tag:::>broken");

        Assertions.assertThat(plain(rendered)).contains("broken");
    }

    @Test
    @DisplayName("an empty template, which is what a blank config key reads as, renders as nothing")
    void anEmptyTemplateIsEmpty() {
        Assertions.assertThat(MiniMessageUtil.parseOrPlain("")).isEqualTo(Component.empty());
        Assertions.assertThat(MiniMessageUtil.parseOrPlain("", Map.of("%a%", "b"))).isEqualTo(Component.empty());
    }

    @Test
    @DisplayName("a key that cannot be a tag name is handled without throwing")
    void anAwkwardKeyIsHandledWithoutThrowing() {
        // Adventure's rule for a tag name is [a-z0-9_-]+, and config keys are not checked against it.
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%Some Key%", "<red>value");
        placeholders.put("%UPPER%", "<red>value");

        Component rendered = MiniMessageUtil.parseOrPlain("x %Some Key% %UPPER%", placeholders);

        Assertions.assertThatCode(() -> plain(rendered)).doesNotThrowAnyException();
        Assertions.assertThat(plain(rendered))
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
        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain("Name: %name%", Map.of("name", "Mallory"))))
                .isEqualTo("Name: %Mallory%");
    }

    @Test
    void anEmptyPlaceholderMapRendersTheTemplate() {
        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain("<gray>plain", Map.of()))).isEqualTo("plain");
    }

    @Test
    @DisplayName("a value naming another placeholder is not expanded again")
    void aValueNamingAnotherPlaceholderIsNotExpanded() {
        Map<String, String> placeholders = Map.of("%a%", "%b%", "%b%", "surprise");

        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain("%a%", placeholders)))
                .as("a value must not be re-scanned for placeholders; that is substitution again")
                .isEqualTo("%b%");
    }

    @Test
    @DisplayName("a slot takes a built component, while values beside it stay literal")
    void aSlotTakesAComponentAndValuesStayLiteral() {
        Component line = Component.text("kept line", NamedTextColor.YELLOW);

        Component rendered = MiniMessageUtil.parseOrPlain("Case %case%:%lines%",
                Map.of("%case%", "<red>ABC"), Map.of("%lines%", line));

        Assertions.assertThat(plain(rendered)).isEqualTo("Case <red>ABC:kept line");
    }

    @Test
    @DisplayName("a blank chat template is switched off, and a blank value takes its fallback")
    void blankTemplatesAndValues() {
        Assertions.assertThat(MiniMessageUtil.chat("  ", Map.of())).isEmpty();
        Assertions.assertThat(MiniMessageUtil.chat("", Map.of())).isEmpty();
        Assertions.assertThat(MiniMessageUtil.chat("Hi %name%", Map.of("%name%", "Ann")).map(MiniMessageUtilTest::plain))
                .contains("Hi Ann");
        Assertions.assertThat(MiniMessageUtil.valueOr(" ", "No reason")).isEqualTo("No reason");
        Assertions.assertThat(MiniMessageUtil.valueOr("", "")).isEmpty();
        Assertions.assertThat(MiniMessageUtil.valueOr("Murder", "No reason")).isEqualTo("Murder");
    }

    @Test
    @DisplayName("a chat line takes slots, and a blank one is still switched off")
    void chatTakesSlots() {
        Component line = Component.text("kept line", NamedTextColor.YELLOW);

        Assertions.assertThat(MiniMessageUtil.chat("Case %case%:%lines%", Map.of("%case%", "<red>ABC"), Map.of("%lines%", line))
                .map(MiniMessageUtilTest::plain))
                .contains("Case <red>ABC:kept line");
        Assertions.assertThat(MiniMessageUtil.chat(" ", Map.of(), Map.of("%lines%", line))).isEmpty();
    }

    @Test
    @DisplayName("a count has the s of its plural beside it: nothing after one, an s after anything else")
    void aCountHasItsPluralBesideIt() {
        String template = "%points% wanted point%points_s% off %players% player%players_s%";

        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain(template, Map.of("%points%", "1", "%players%", "2"))))
                .isEqualTo("1 wanted point off 2 players");
        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain(template, Map.of("%points%", "0", "%players%", "1"))))
                .isEqualTo("0 wanted points off 1 player");
    }

    @Test
    @DisplayName("a template that asks for no plural is rendered as before")
    void noPluralUnlessAsked() {
        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain("%count% of them", Map.of("%count%", "1"))))
                .isEqualTo("1 of them");
    }

    @Test
    @DisplayName("a chat line has the s of its plural beside a count bound through Messages.value")
    void aChatLineHasItsPlural() {
        Assertions.assertThat(plain(MiniMessage.miniMessage().deserialize("<count> clue<count_s>", Messages.value("count", "1"))))
                .isEqualTo("1 clue");
        Assertions.assertThat(plain(MiniMessage.miniMessage().deserialize("<count> clue<count_s>", Messages.value("count", "2"))))
                .isEqualTo("2 clues");
    }

    @Test
    @DisplayName("a placeholder bound under a name ending in _s is kept, and no plural is bound over it")
    void aBoundNameIsNotTakenByThePlural() {
        Map<String, String> placeholders = new LinkedHashMap<>();
        placeholders.put("%count%", "1");
        placeholders.put("%count_s%", "its own value");

        Assertions.assertThat(plain(MiniMessageUtil.parseOrPlain("%count% and %count_s%", placeholders)))
                .isEqualTo("1 and its own value");
    }
}
