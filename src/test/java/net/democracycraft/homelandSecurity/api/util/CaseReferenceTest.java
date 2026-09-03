package net.democracycraft.homelandSecurity.api.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CaseReferenceTest {

    private static final UUID CASE = UUID.fromString("8f14e45f-ceea-467a-9575-1b2c3d4e5f60");

    @Test
    void rendersAsAReferenceNumber() {
        assertThat(CaseReference.of(CASE)).isEqualTo("8F14-E45F");
    }

    @Test
    @DisplayName("the digits are unchanged from the raw form")
    void digitsMatchTheFirstEightHexCharacters() {
        // The stated compatibility promise: a reference written down before the change still
        // matches the same case after it.
        String rawPrefix = CASE.toString().replace("-", "").substring(0, 8).toUpperCase(java.util.Locale.ROOT);

        assertThat(CaseReference.of(CASE).replace("-", "")).isEqualTo(rawPrefix);
    }

    @Test
    void nullRendersAsUnknown() {
        assertThat(CaseReference.of(null)).isEqualTo("UNKNOWN");
    }

    @Test
    void matchesWithAndWithoutTheHyphen() {
        assertThat(CaseReference.matches(CASE, "8F14-E45F")).isTrue();
        assertThat(CaseReference.matches(CASE, "8F14E45F")).isTrue();
    }

    @Test
    void matchesRegardlessOfCaseAndSurroundingSpace() {
        assertThat(CaseReference.matches(CASE, "  8f14-e45f  ")).isTrue();
    }

    @Test
    void aFourCharacterPrefixIsEnough() {
        assertThat(CaseReference.matches(CASE, "8F14")).isTrue();
    }

    @Test
    void threeCharactersIsTooShort() {
        assertThat(CaseReference.matches(CASE, "8F1")).isFalse();
    }

    @Test
    void aWrongReferenceDoesNotMatch() {
        assertThat(CaseReference.matches(CASE, "A3F9")).isFalse();
    }

    @Test
    void nullsDoNotMatch() {
        assertThat(CaseReference.matches(null, "8F14")).isFalse();
        assertThat(CaseReference.matches(CASE, null)).isFalse();
    }
}
