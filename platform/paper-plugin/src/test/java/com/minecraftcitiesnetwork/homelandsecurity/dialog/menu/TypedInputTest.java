package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import io.papermc.paper.dialog.DialogResponseView;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

/**
 * What a text box sends back is whatever the client chose to send. The vanilla client keeps to the
 * box's length and refuses the colour-code character; a modified one does neither, and on a live
 * server a reason of five thousand characters was stored whole.
 */
class TypedInputTest {

    private static DialogResponseView typing(String key, String text) {
        DialogResponseView response = Mockito.mock(DialogResponseView.class);
        Mockito.when(response.getText(key)).thenReturn(text);
        return response;
    }

    @Test
    @DisplayName("what was typed is cut to the length it is read with")
    void cutToTheBoxLength() {
        String typed = MenuDialogs.typed(typing("reason", "x".repeat(5_000)), "reason", 12);

        Assertions.assertThat(typed).hasSize(12);
    }

    @Test
    @DisplayName("two boxes with one key are each held to their own length")
    void oneKeyTwoLengths() {
        DialogResponseView response = typing("find", "z".repeat(100));

        Assertions.assertThat(MenuDialogs.typed(response, "find", 64)).hasSize(64);
        Assertions.assertThat(MenuDialogs.typed(response, "find", 32)).hasSize(32);
    }

    @Test
    @DisplayName("no length reads past the longest any box here has")
    void cutAtTheLongest() {
        String typed = MenuDialogs.typed(typing("any", "y".repeat(50_000)), "any", Integer.MAX_VALUE);

        Assertions.assertThat(typed.length()).isEqualTo(MenuDialogs.LONGEST_TYPED);
    }

    @Test
    @DisplayName("a number longer than its box is refused, not cut down to one the box accepts")
    void aTooLongNumberIsRefused() {
        String twenty = MenuDialogs.typed(typing("progress", "9".repeat(20)), "progress", TypedAmounts.WHOLE_NUMBER_READ_LENGTH);
        String nine = MenuDialogs.typed(typing("progress", "9".repeat(9)), "progress", TypedAmounts.WHOLE_NUMBER_READ_LENGTH);

        Assertions.assertThat(TypedAmounts.wholeNumber(twenty)).isInstanceOf(Parsed.Refused.class);
        Assertions.assertThat(TypedAmounts.wholeNumber(nine)).isEqualTo(new Parsed.Ok<>(999_999_999));
    }

    @Test
    @DisplayName("a cut never splits a character outside the basic plane")
    void cutKeepsPairsWhole() {
        String face = "😀";

        Assertions.assertThat(MenuDialogs.typed(typing("k", face.repeat(4)), "k", 5)).isEqualTo(face.repeat(2));
        Assertions.assertThat(MenuDialogs.fit("a" + face, 2)).isEqualTo("a");
    }

    @Test
    @DisplayName("the character that starts a colour code is dropped, and so are control characters")
    void dropsWhatNoBoxAccepts() {
        String typed = MenuDialogs.typed(typing("k", "  §4red §kmagic\u0000 tab\there\u007f  "), "k", 64);

        Assertions.assertThat(typed).isEqualTo("4red kmagic tabhere");
    }

    @Test
    @DisplayName("spaces round what was typed do not use up the box's length")
    void leadingSpacesAreFree() {
        String typed = MenuDialogs.typed(typing("k", "  " + "x".repeat(10)), "k", 10);

        Assertions.assertThat(typed).isEqualTo("x".repeat(10));
    }

    @Test
    @DisplayName("a format character, such as the right-to-left override, is dropped")
    void dropsFormatCharacters() {
        String typed = MenuDialogs.typed(typing("k", "a\u202Eb\u200Bc"), "k", 64);

        Assertions.assertThat(typed).isEqualTo("abc");
    }

    @Test
    @DisplayName("the zero-width joiner stays, so an emoji made of several stays one")
    void keepsTheZeroWidthJoiner() {
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67";

        Assertions.assertThat(MenuDialogs.typed(typing("k", family), "k", 64)).isEqualTo(family);
    }

    @Test
    @DisplayName("an amount box is read one character past its length")
    void amountsAreReadPastTheirBox() {
        Assertions.assertThat(TypedAmounts.readLength(16)).isEqualTo(17);
        Assertions.assertThat(TypedAmounts.WHOLE_NUMBER_READ_LENGTH).isEqualTo(TypedAmounts.readLength(9));
    }

    @Test
    @DisplayName("ordinary text, other alphabets and a line break in a tall box come through as typed")
    void keepsOrdinaryText() {
        String typed = MenuDialogs.typed(typing("k", "Armed robbery\n日本語 ÅÄÖ <red> %player%"), "k", 64);

        Assertions.assertThat(typed).isEqualTo("Armed robbery\n日本語 ÅÄÖ <red> %player%");
    }

    @Test
    @DisplayName("a box left empty, or not sent at all, is the empty string")
    void emptyWhenAbsent() {
        Assertions.assertThat(MenuDialogs.typed(typing("k", null), "k", 64)).isEmpty();
        Assertions.assertThat(MenuDialogs.typed(typing("k", "   "), "k", 64)).isEmpty();
    }

    @Test
    @DisplayName("a choice is the option sent only when it was one of those offered")
    void chosenOnlyFromWhatWasOffered() {
        List<String> offered = List.of("add", "reduce", "set");

        Assertions.assertThat(MenuDialogs.chosen(typing("adjustment", "set"), "adjustment", offered)).contains("set");
        Assertions.assertThat(MenuDialogs.chosen(typing("adjustment", "delete-everything"), "adjustment", offered)).isEmpty();
        Assertions.assertThat(MenuDialogs.chosen(typing("adjustment", null), "adjustment", offered)).isEmpty();
    }

    @Test
    @DisplayName("a choice read as a value is the offered value whose id was sent, and nothing else")
    void chosenValueOnlyFromWhatWasOffered() {
        List<Integer> offered = List.of(1, 2, 3);

        Assertions.assertThat(MenuDialogs.chosen(typing("page", "2"), "page", offered, String::valueOf)).contains(2);
        Assertions.assertThat(MenuDialogs.chosen(typing("page", "4"), "page", offered, String::valueOf)).isEmpty();
        Assertions.assertThat(MenuDialogs.chosen(typing("page", null), "page", offered, String::valueOf)).isEmpty();
    }
}
