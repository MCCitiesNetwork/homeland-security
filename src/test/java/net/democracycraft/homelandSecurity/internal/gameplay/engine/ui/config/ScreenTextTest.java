package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ScreenTextTest {

    private record Settings(@NotNull String titleArea, @NotNull String titleSubject, @NotNull String line)
            implements ScreenSettings {
    }

    private static final Settings SETTINGS =
            new Settings("CASE %case_reference%", "Suspects of %victim%", "<gray>%count% suspects");

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void theTitleIsTheAreaAndTheSubjectWithThePlaceholdersBound() {
        ScreenText<Settings> text = new ScreenText<>(SETTINGS,
                Map.of("%case_reference%", "F524-367B", "%victim%", "Alex"));

        assertThat(plain(text.area())).isEqualTo("CASE F524-367B");
        assertThat(plain(text.title())).isEqualTo("Suspects of Alex");
    }

    @Test
    void extraPlaceholdersJoinTheScreensOwn() {
        ScreenText<Settings> text = new ScreenText<>(SETTINGS, Map.of("%count%", "2"));

        assertThat(plain(text.text(text.settings().line()))).isEqualTo("2 suspects");
        assertThat(plain(text.text(text.settings().line(), Map.of("%count%", "5")))).isEqualTo("5 suspects");
    }

    @Test
    void tagsBindAsComponentsBesideTheTextValues() {
        ScreenText<Settings> text = new ScreenText<>(SETTINGS, Map.of("%victim%", "Alex"));

        Component line = text.text("%victim% is %status% after %count%", Map.of("%count%", "2 days"),
                Map.of("%status%", Component.text("OPEN", NamedTextColor.GREEN)));

        assertThat(plain(line)).isEqualTo("Alex is OPEN after 2 days");
        assertThat(line.children()).anySatisfy(child -> assertThat(child.color()).isEqualTo(NamedTextColor.GREEN));
    }

    @Test
    void aValueIsNeverReadAsMarkup() {
        ScreenText<Settings> text = new ScreenText<>(SETTINGS,
                Map.of("%victim%", "<click:run_command:'/op evil'>Alex"));

        Component title = text.title();

        assertThat(plain(title)).isEqualTo("Suspects of <click:run_command:'/op evil'>Alex");
        assertThat(title.clickEvent()).isNull();
        assertThat(title.children()).allSatisfy(child -> assertThat(child.clickEvent()).isNotEqualTo(
                ClickEvent.runCommand("/op evil")));
    }
}
