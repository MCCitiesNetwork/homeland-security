package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.InvestigationStepsMenuConfig.StepRowStatus;
import org.junit.jupiter.api.Test;

import java.util.Map;
import org.assertj.core.api.Assertions;


class InvestigationStepsMenuConfigTest {

    private static final InvestigationStepsMenuConfig CONFIG = new InvestigationStepsMenuConfig(
            new InvestigationStepsMenuSettings("CASE %case_reference%", "My steps", "entry",
                    "<green>Done", "<aqua>In Progress", "<dark_gray>Locked", "Track", "Tracked"),
            Map.of("%case_reference%", "F524-367B"));

    @Test
    void aStatusLabelIsPlainTextSoItCanRideInARowPlaceholder() {
        Assertions.assertThat(CONFIG.statusLabel(StepRowStatus.COMPLETED)).isEqualTo("Done");
        Assertions.assertThat(CONFIG.statusLabel(StepRowStatus.CURRENT)).isEqualTo("In Progress");
        Assertions.assertThat(CONFIG.statusLabel(StepRowStatus.PENDING)).isEqualTo("Locked");
    }
}
