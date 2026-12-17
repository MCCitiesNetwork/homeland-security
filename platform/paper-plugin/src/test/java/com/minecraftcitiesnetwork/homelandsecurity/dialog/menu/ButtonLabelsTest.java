package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


class ButtonLabelsTest {

    private final DialogStyle style = DialogStyles.style();

    @Test
    @DisplayName("each role colours its label; actions, irreversible actions, exits and page turns are bold")
    void eachRoleColoursItsLabel() {
        Component open = ButtonRole.OPEN.render(Component.text("Suspects"), style);
        Assertions.assertThat(open.color()).isEqualTo(TextColor.color(0xFFFFFF));
        Assertions.assertThat(open.decoration(TextDecoration.BOLD)).isNotEqualTo(TextDecoration.State.TRUE);
        Assertions.assertThat(ButtonRole.ACTION.render(Component.text("Claim"), style).decoration(TextDecoration.BOLD))
                .isEqualTo(TextDecoration.State.TRUE);
        Assertions.assertThat(ButtonRole.IRREVERSIBLE.render(Component.text("Delete"), style).color())
                .isEqualTo(TextColor.color(0xFF2E2E));

        Component exit = ButtonRole.EXIT.render(Component.text("Back"), style);
        Assertions.assertThat(exit.color()).isEqualTo(TextColor.color(0xFF4D4D));
        Assertions.assertThat(exit.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);
        Assertions.assertThat(ButtonRole.SETTING.render(Component.text("Notify"), style).decoration(TextDecoration.BOLD))
                .isNotEqualTo(TextDecoration.State.TRUE);
        Component next = ButtonRole.PAGING.render(Component.text("Next"), style);
        Assertions.assertThat(next.color()).isEqualTo(TextColor.color(0x2EE6A6));
        Assertions.assertThat(next.decoration(TextDecoration.BOLD)).isEqualTo(TextDecoration.State.TRUE);
    }

    @Test
    @DisplayName("a row keeps the colours of its parts")
    void aRowKeepsItsColours() {
        Component row = Component.text("00f3", NamedTextColor.WHITE).append(Component.text(" | ", NamedTextColor.DARK_GRAY));
        Assertions.assertThat(ButtonRole.ROW.render(row, style)).isEqualTo(row);
    }
}
