package net.democracycraft.homelandSecurity.internal.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdentifiedTest {

    private enum Mode implements Identified {
        FAST("fast"),
        SLOW("Slow");

        private final String id;

        Mode(String id) {
            this.id = id;
        }

        @Override
        public String id() {
            return id;
        }
    }

    @Test
    void findsTheConstantWhoseIdMatchesExactly() {
        assertThat(Identified.byId(Mode.class, "fast")).contains(Mode.FAST);
        assertThat(Identified.byId(Mode.class, "Slow")).contains(Mode.SLOW);
    }

    @Test
    void exactLookupRefusesAnotherCaseAndNothingAtAll() {
        assertThat(Identified.byId(Mode.class, "FAST")).isEmpty();
        assertThat(Identified.byId(Mode.class, "medium")).isEmpty();
        assertThat(Identified.byId(Mode.class, null)).isEmpty();
    }

    @Test
    void ignoringCaseFindsEitherSpelling() {
        assertThat(Identified.byIdIgnoringCase(Mode.class, "FAST")).contains(Mode.FAST);
        assertThat(Identified.byIdIgnoringCase(Mode.class, "slow")).contains(Mode.SLOW);
        assertThat(Identified.byIdIgnoringCase(Mode.class, null)).isEmpty();
    }
}
