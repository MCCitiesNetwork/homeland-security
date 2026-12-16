package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.StyleColour;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.assertj.core.api.Assertions;


class BreadcrumbTest {

    private final DialogStyle style = DialogStyles.style();

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    @DisplayName("the title is the area in bold open colour, a dark grey separator, and the subject in the value colour")
    void titleHasThreeStyledParts() {
        Component title = Breadcrumb.title(style, Component.text("CASE F524-367B"), Component.text("Suspects"));

        Assertions.assertThat(plain(title)).isEqualTo("CASE F524-367B » Suspects");
        List<Component> parts = title.children();
        Assertions.assertThat(parts).hasSize(3);

        Component area = parts.get(0);
        Assertions.assertThat(plain(area)).isEqualTo("CASE F524-367B");
        Assertions.assertThat(area.color()).isEqualTo(style.colour(StyleColour.AREA));
        Assertions.assertThat(area.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);

        Component separator = parts.get(1);
        Assertions.assertThat(plain(separator)).isEqualTo(" » ");
        Assertions.assertThat(separator.color()).isEqualTo(NamedTextColor.DARK_GRAY);
        Assertions.assertThat(separator.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);

        Component subject = parts.get(2);
        Assertions.assertThat(plain(subject)).isEqualTo("Suspects");
        Assertions.assertThat(subject.color()).isEqualTo(style.colour(StyleColour.VALUE));
        Assertions.assertThat(subject.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);
    }

    @Test
    @DisplayName("the title leaves the area's text as given")
    void titleDoesNotChangeCase() {
        Component title = Breadcrumb.title(style, Component.text("Case"), Component.text("Suspects"));
        Assertions.assertThat(plain(title.children().get(0))).isEqualTo("Case");
    }

    @Test
    @DisplayName("an error status line is a cross and the text, in the error colour")
    void errorStatusLine() {
        StatusLine line = StatusLine.error(Component.text("Reason is required."));

        Assertions.assertThat(line.kind()).isEqualTo(StatusLine.Kind.ERROR);
        Component component = line.component(style);
        Assertions.assertThat(plain(component)).isEqualTo("✘ Reason is required.");
        Assertions.assertThat(component.color()).isEqualTo(style.colour(StyleColour.ERROR));
    }

    @Test
    @DisplayName("a success status line is a tick and the text, in the success colour")
    void okStatusLine() {
        StatusLine line = StatusLine.ok(Component.text("Charge filed."));

        Assertions.assertThat(line.kind()).isEqualTo(StatusLine.Kind.SUCCESS);
        Component component = line.component(style);
        Assertions.assertThat(plain(component)).isEqualTo("✔ Charge filed.");
        Assertions.assertThat(component.color()).isEqualTo(style.colour(StyleColour.SUCCESS));
    }
}
