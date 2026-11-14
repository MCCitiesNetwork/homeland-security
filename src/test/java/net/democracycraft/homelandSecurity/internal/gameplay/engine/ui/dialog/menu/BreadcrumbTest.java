package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.StyleColour;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.kyori.adventure.text.Component.text;
import static org.assertj.core.api.Assertions.assertThat;

class BreadcrumbTest {

    private final DialogStyle style = DialogStyles.style();

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    @DisplayName("the title is the area in bold open colour, a dark grey separator, and the subject in the value colour")
    void titleHasThreeStyledParts() {
        Component title = Breadcrumb.title(style, text("CASE F524-367B"), text("Suspects"));

        assertThat(plain(title)).isEqualTo("CASE F524-367B » Suspects");
        List<Component> parts = title.children();
        assertThat(parts).hasSize(3);

        Component area = parts.get(0);
        assertThat(plain(area)).isEqualTo("CASE F524-367B");
        assertThat(area.color()).isEqualTo(style.colour(StyleColour.AREA));
        assertThat(area.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);

        Component separator = parts.get(1);
        assertThat(plain(separator)).isEqualTo(" » ");
        assertThat(separator.color()).isEqualTo(NamedTextColor.DARK_GRAY);
        assertThat(separator.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);

        Component subject = parts.get(2);
        assertThat(plain(subject)).isEqualTo("Suspects");
        assertThat(subject.color()).isEqualTo(style.colour(StyleColour.VALUE));
        assertThat(subject.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);
    }

    @Test
    @DisplayName("the title leaves the area's text as given")
    void titleDoesNotChangeCase() {
        Component title = Breadcrumb.title(style, text("Case"), text("Suspects"));
        assertThat(plain(title.children().get(0))).isEqualTo("Case");
    }

    @Test
    @DisplayName("an error status line is a cross and the text, in the error colour")
    void errorStatusLine() {
        StatusLine line = StatusLine.error(text("Reason is required."));

        assertThat(line.success()).isFalse();
        Component component = line.component(style);
        assertThat(plain(component)).isEqualTo("✘ Reason is required.");
        assertThat(component.color()).isEqualTo(style.colour(StyleColour.ERROR));
    }

    @Test
    @DisplayName("a success status line is a tick and the text, in the success colour")
    void okStatusLine() {
        StatusLine line = StatusLine.ok(text("Charge filed."));

        assertThat(line.success()).isTrue();
        Component component = line.component(style);
        assertThat(plain(component)).isEqualTo("✔ Charge filed.");
        assertThat(component.color()).isEqualTo(style.colour(StyleColour.SUCCESS));
    }
}
