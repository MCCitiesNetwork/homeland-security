package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import net.democracycraft.homelandSecurity.fixtures.DialogStyles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ButtonLabelsTest {

    private final DialogStyle style = DialogStyles.style();

    @Test
    @DisplayName("each role colours its label, and the three that act are bold")
    void eachRoleColoursItsLabel() {
        Component open = ButtonRole.OPEN.render(Component.text("Suspects"), style);
        assertThat(open.color()).isEqualTo(TextColor.color(0x00AAFF));
        assertThat(open.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);
        assertThat(ButtonRole.ACTION.render(Component.text("Claim"), style).decoration(TextDecoration.BOLD))
                .isEqualTo(TextDecoration.State.TRUE);
        assertThat(ButtonRole.IRREVERSIBLE.render(Component.text("Delete"), style).color())
                .isEqualTo(TextColor.color(0xFF8080));

        Component exit = ButtonRole.EXIT.render(Component.text("Back"), style);
        assertThat(exit.color()).isEqualTo(TextColor.color(0x9AA4BA));
        assertThat(exit.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);
        assertThat(ButtonRole.SETTING.render(Component.text("Notify"), style).decoration(TextDecoration.BOLD))
                .isNotEqualTo(TextDecoration.State.TRUE);
        assertThat(ButtonRole.PAGING.render(Component.text("Next"), style).color())
                .isEqualTo(TextColor.color(0x66CCFF));
    }

    @Test
    @DisplayName("a row keeps the colours of its parts")
    void aRowKeepsItsColours() {
        Component row = Component.text("00f3", NamedTextColor.WHITE).append(Component.text(" | ", NamedTextColor.DARK_GRAY));
        assertThat(ButtonRole.ROW.render(row, style)).isEqualTo(row);
    }
}
