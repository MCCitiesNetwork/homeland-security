package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class FightLimitsTest {

    @Test
    void theLimitsAreTheLifecycleConfigsNumbers() {
        InvestigationLifecycleSettings config = Mockito.mock(InvestigationLifecycleSettings.class);
        Mockito.when(config.fightInactivityTimeoutSeconds()).thenReturn(45);
        Mockito.when(config.fightMaxDistanceBlocks()).thenReturn(60);

        FightLimits limits = FightLimits.from(() -> config);

        Assertions.assertThat(limits.inactivityWindowMillis()).isEqualTo(45_000L);
        Assertions.assertThat(limits.maxJoinDistanceBlocks()).isEqualTo(60.0D);
    }

    @Test
    void aConfigThatHasNotLoadedYetGivesTheDefaults() {
        Supplier<InvestigationLifecycleSettings> notLoaded = () -> {
            throw new IllegalStateException("InvestigationLifecycleSettings is not initialized yet.");
        };

        Assertions.assertThat(FightLimits.from(notLoaded)).isEqualTo(FightLimits.DEFAULT);
    }

    @Test
    void aDefectInTheSupplierIsNotHiddenAsAConfigNotLoaded() {
        Supplier<InvestigationLifecycleSettings> broken = () -> {
            throw new NullPointerException("a defect");
        };

        Assertions.assertThatThrownBy(() -> FightLimits.from(broken)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void aConfigHoldingZeroesGivesTheDefaults() {
        InvestigationLifecycleSettings config = new InvestigationLifecycleSettings(
                30, 2, 1, 1, "%case%", 15, 10, 0.0D, 0, 30, 0.8D, false, 0, 1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 10, 5, 1.0D, 10, true);

        Assertions.assertThat(FightLimits.from(() -> config)).isEqualTo(FightLimits.DEFAULT);
    }
}
