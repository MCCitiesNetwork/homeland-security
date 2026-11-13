package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * When taking a detective off a case sends it back to reported: only when an open case is left with
 * nobody on it.
 */
class CaseAdministrationTest {

    @Test
    @DisplayName("an open case left with no detective goes back to reported")
    void openAndEmptyIsReleased() {
        assertThat(CaseAdministration.releasesWhenEmptied(0, InvestigationStatus.OPEN)).isTrue();
    }

    @Test
    @DisplayName("an open case with a detective left stays open")
    void openWithADetectiveLeftStays() {
        assertThat(CaseAdministration.releasesWhenEmptied(1, InvestigationStatus.OPEN)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = InvestigationStatus.class, names = "OPEN", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a case in any other status is not released, even with nobody on it")
    void otherStatusesStay(InvestigationStatus status) {
        assertThat(CaseAdministration.releasesWhenEmptied(0, status)).isFalse();
    }
}
