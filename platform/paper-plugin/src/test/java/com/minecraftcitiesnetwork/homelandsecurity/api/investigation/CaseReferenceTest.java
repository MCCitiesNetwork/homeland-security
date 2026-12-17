package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import org.assertj.core.api.Assertions;

import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CaseReferenceTest {

    private static final UUID CASE = UUID.fromString("8f14e45f-ceea-467a-9575-1b2c3d4e5f60");

    @Test
    void rendersAsAReferenceNumber() {
        Assertions.assertThat(CaseReference.of(CASE)).isEqualTo("8F14-E45F");
    }

    @Test
    @DisplayName("the digits are unchanged from the raw form")
    void digitsMatchTheFirstEightHexCharacters() {
        // The stated compatibility promise: a reference written down before the change still
        // matches the same case after it.
        String rawPrefix = CASE.toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);

        Assertions.assertThat(CaseReference.of(CASE).replace("-", "")).isEqualTo(rawPrefix);
    }

    @Test
    void noIdentifierRendersAsUnknown() {
        Assertions.assertThat(CaseReference.unknown()).isEqualTo("UNKNOWN");
    }

    @Test
    void matchesWithAndWithoutTheHyphen() {
        Assertions.assertThat(CaseReference.matches(CASE, "8F14-E45F")).isTrue();
        Assertions.assertThat(CaseReference.matches(CASE, "8F14E45F")).isTrue();
    }

    @Test
    void theLabelIsTheReferenceWithAHashInFront() {
        Assertions.assertThat(CaseReference.label(CASE)).isEqualTo("#8F14-E45F");
    }

    @Test
    void aTypedHashDoesNotStopAMatch() {
        Assertions.assertThat(CaseReference.matches(CASE, "#8F14-E45F")).isTrue();
        Assertions.assertThat(CaseReference.matches(CASE, CaseReference.label(CASE))).isTrue();
    }

    @Test
    void matchesRegardlessOfCaseAndSurroundingSpace() {
        Assertions.assertThat(CaseReference.matches(CASE, "  8f14-e45f  ")).isTrue();
    }

    @Test
    void aFourCharacterPrefixIsEnough() {
        Assertions.assertThat(CaseReference.matches(CASE, "8F14")).isTrue();
    }

    @Test
    void threeCharactersIsTooShort() {
        Assertions.assertThat(CaseReference.matches(CASE, "8F1")).isFalse();
    }

    @Test
    void aWrongReferenceDoesNotMatch() {
        Assertions.assertThat(CaseReference.matches(CASE, "A3F9")).isFalse();
    }

    @Test
    void aBlankReferenceDoesNotMatch() {
        Assertions.assertThat(CaseReference.matches(CASE, "")).isFalse();
    }
}
