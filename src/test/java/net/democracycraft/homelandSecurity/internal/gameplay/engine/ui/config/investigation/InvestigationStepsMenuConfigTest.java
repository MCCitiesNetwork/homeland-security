package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationStepsMenuConfig.StepRowStatus;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InvestigationStepsMenuConfigTest {

    private static final InvestigationStepsMenuConfig CONFIG = new InvestigationStepsMenuConfig(
            new InvestigationStepsMenuSettings("CASE %case_reference%", "My steps", "entry",
                    "<green>Done", "<aqua>In Progress", "<dark_gray>Locked", "Track", "Tracked"),
            Map.of("%case_reference%", "F524-367B"));

    @Test
    void aStatusLabelIsPlainTextSoItCanRideInARowPlaceholder() {
        assertThat(CONFIG.statusLabel(StepRowStatus.COMPLETED)).isEqualTo("Done");
        assertThat(CONFIG.statusLabel(StepRowStatus.CURRENT)).isEqualTo("In Progress");
        assertThat(CONFIG.statusLabel(StepRowStatus.PENDING)).isEqualTo("Locked");
    }
}
