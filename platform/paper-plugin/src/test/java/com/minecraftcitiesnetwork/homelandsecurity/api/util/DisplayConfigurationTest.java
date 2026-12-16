package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

/**
 * The static settings another plugin can reach are replaced one by one, so a null has to be refused
 * before the first of them changes, never halfway.
 */
class DisplayConfigurationTest {

    @Test
    @DisplayName("a null none text leaves the unknown name as it was")
    void playerNamesRefuseBeforeChangingAnything() {
        String before = PlayerNames.unknownName();

        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> PlayerNames.configure("Somebody else", null));

        Assertions.assertThat(PlayerNames.unknownName()).isEqualTo(before);
    }

    @Test
    @DisplayName("a null yes text leaves the status labels as they were")
    void displayValuesRefuseBeforeChangingAnything() {
        String before = DisplayValues.status(InvestigationStatus.OPEN);

        Assertions.assertThatNullPointerException()
                .isThrownBy(() -> DisplayValues.configure(Map.of(InvestigationStatus.OPEN, "Changed"), Map.of(), Map.of(),
                        null, "No", "yyyy-MM-dd"));

        Assertions.assertThat(DisplayValues.status(InvestigationStatus.OPEN)).isEqualTo(before);
    }

    @Test
    @DisplayName("a section of display-config.yml written as an empty map is taken, not refused")
    void anEmptyMapIsTaken() {
        Assertions.assertThatCode(() -> {
            DisplayValues.configure(Map.of(), Map.of(), Map.of(), "Yes", "No", "yyyy-MM-dd");
            DisplayValues.configureHazards(Map.of());
            DisplayValues.configureAttackTypes(Map.of(), "");
        }).doesNotThrowAnyException();
    }
}
