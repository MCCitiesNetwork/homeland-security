package com.minecraftcitiesnetwork.homelandsecurity.investigation.progress;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.DetectiveDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;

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

        Assertions.assertThat(investigation.getDetectiveProgress(detective)).isEqualTo(47);
        Assertions.assertThat(saves).hasValue(0);
    }

    @Test
    void settingTheProgressItAlreadyHasDoesNotSaveTheCase() {
        investigation.setDetectiveProgress(detective, 31);

        Assertions.assertThat(saves).hasValue(0);
    }

    @Test
    void anAwardStillSavesTheCase() {
        investigation.setDetectiveProgress(detective, 39);

        Assertions.assertThat(investigation.getDetectiveProgress(detective)).isEqualTo(39);
        Assertions.assertThat(saves).hasValue(1);
    }

    private MurderInvestigationImp murderWithDetective(int progress) {
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.when(corpse.uniqueIdentifier()).thenReturn(UUID.fromString("d1e7d95a-62b1-472b-8f50-9a658dfee372"));
        return new MurderInvestigationImp(
                UUID.fromString("f08c57de-d190-4136-ac73-a83b19271dc6"),
                Mockito.mock(MurderVictim.class),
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
