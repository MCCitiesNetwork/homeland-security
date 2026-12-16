package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import org.assertj.core.api.Assertions;

import org.junit.jupiter.api.Test;

/**
 * A text box starts with no more than it may hold: Paper refuses a dialog whose box starts longer.
 */
class TextBoxFitTest {

    @Test
    void anInitialValueLongerThanTheBoxIsCutToItAndAShorterOneIsLeftAlone() {
        Assertions.assertThat(MenuDialogs.fit("abcdefgh", 5)).isEqualTo("abcde");
        Assertions.assertThat(MenuDialogs.fit("abc", 5)).isEqualTo("abc");
        Assertions.assertThat(MenuDialogs.fit("", 5)).isEmpty();
    }
}
