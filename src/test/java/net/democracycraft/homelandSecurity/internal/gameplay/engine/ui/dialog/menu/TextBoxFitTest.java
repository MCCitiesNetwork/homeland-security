package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * A text box starts with no more than it may hold: Paper refuses a dialog whose box starts longer.
 */
class TextBoxFitTest {

    @Test
    void anInitialValueLongerThanTheBoxIsCutToItAndAShorterOneIsLeftAlone() {
        assertThat(MenuDialogs.fit("abcdefgh", 5)).isEqualTo("abcde");
        assertThat(MenuDialogs.fit("abc", 5)).isEqualTo("abc");
        assertThat(MenuDialogs.fit("", 5)).isEmpty();
    }
}
