package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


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
        Assertions.assertThat(Identified.byId(Mode.class, "fast")).contains(Mode.FAST);
        Assertions.assertThat(Identified.byId(Mode.class, "Slow")).contains(Mode.SLOW);
    }

    @Test
    void exactLookupRefusesAnotherCaseAndNothingAtAll() {
        Assertions.assertThat(Identified.byId(Mode.class, "FAST")).isEmpty();
        Assertions.assertThat(Identified.byId(Mode.class, "medium")).isEmpty();
        Assertions.assertThat(Identified.byId(Mode.class, "")).isEmpty();
    }

    @Test
    void ignoringCaseFindsEitherSpelling() {
        Assertions.assertThat(Identified.byIdIgnoringCase(Mode.class, "FAST")).contains(Mode.FAST);
        Assertions.assertThat(Identified.byIdIgnoringCase(Mode.class, "slow")).contains(Mode.SLOW);
        Assertions.assertThat(Identified.byIdIgnoringCase(Mode.class, "")).isEmpty();
    }
}
