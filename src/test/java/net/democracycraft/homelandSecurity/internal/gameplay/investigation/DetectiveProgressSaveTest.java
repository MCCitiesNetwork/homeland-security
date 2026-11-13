package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.fixtures.Fights;
import net.democracycraft.homelandSecurity.internal.data.investigation.DetectiveDtoImp;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

/**
 * Progress put back at boot saves nothing.
 * <p>
 * Every progress session the boot restored used to start a save of its whole case: every attack and
 * item clue of it sent again, to write progress that lives in the session tables anyway.
 */
class DetectiveProgressSaveTest {

    private final UUID detective = UUID.fromString("03637fad-4374-4ac6-8c19-bd52b7fa638a");
    private final AtomicInteger saves = new AtomicInteger();
    private final MurderInvestigationImp investigation = murderWithDetective(31);

    DetectiveProgressSaveTest() {
        investigation.setOnMutateCallback(saves::incrementAndGet);
    }

    @Test
    void restoringProgressDoesNotSaveTheCase() {
        investigation.restoreDetectiveProgress(detective, 47);

        assertThat(investigation.getDetectiveProgress(detective)).isEqualTo(47);
        assertThat(saves).hasValue(0);
    }

    @Test
    void settingTheProgressItAlreadyHasDoesNotSaveTheCase() {
        investigation.setDetectiveProgress(detective, 31);

        assertThat(saves).hasValue(0);
    }

    @Test
    void anAwardStillSavesTheCase() {
        investigation.setDetectiveProgress(detective, 39);

        assertThat(investigation.getDetectiveProgress(detective)).isEqualTo(39);
        assertThat(saves).hasValue(1);
    }

    private MurderInvestigationImp murderWithDetective(int progress) {
        Corpse<?> corpse = mock(Corpse.class);
        when(corpse.getUniqueIdentifier()).thenReturn(UUID.fromString("d1e7d95a-62b1-472b-8f50-9a658dfee372"));
        return new MurderInvestigationImp(
                UUID.fromString("f08c57de-d190-4136-ac73-a83b19271dc6"),
                mock(MurderVictim.class),
                List.of(),
                new Location(null, 12, 64, -40),
                Component.text("Case"),
                InvestigationStatus.OPEN,
                false,
                List.of(),
                corpse,
                Fights.fight().build(),
                List.of(new DetectiveDtoImp(detective, progress)));
    }
}
