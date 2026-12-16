package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MurderInvestigationEntityTest {

    private static MurderInvestigationEntity row(String deathCause) {
        return new MurderInvestigationEntity(Players.ALICE, false, Players.ALICE, deathCause);
    }

    @Test
    @DisplayName("a stored cause is read as typed, whatever its case or padding")
    void aStoredCauseIsRead() {
        Assertions.assertThat(row(" melee ").storedDeathCause()).contains(DeathCause.MELEE);
    }

    @Test
    @DisplayName("a cause this plugin does not know reads as unknown")
    void anUnknownCauseReadsAsUnknown() {
        Assertions.assertThat(row("DISINTEGRATED").storedDeathCause()).contains(DeathCause.UNKNOWN);
    }

    @Test
    @DisplayName("a blank column leaves the case without a cause, so it is not built")
    void aBlankColumnIsNoCause() {
        Assertions.assertThat(row(" ").storedDeathCause()).isEmpty();
        Assertions.assertThat(row("").storedDeathCause()).isEmpty();
    }
}
