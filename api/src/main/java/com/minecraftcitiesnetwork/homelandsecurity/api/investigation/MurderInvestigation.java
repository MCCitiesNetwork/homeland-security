package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface MurderInvestigation extends Investigation<MurderVictim, MurderPerpetrator> {
    boolean isCorpse(@NotNull Corpse<?> corpse);

    @NotNull Corpse<?> corpse();

    /**
     * @return fight snapshot associated with this murder investigation.
     */
    @NotNull FightDto fight();

    @Override
    @NotNull MurderInvestigationDto toDto();

    @Override
    @NotNull Optional<MurderCrimeScene> crimeScene();

    void setCrimeScene(@NotNull MurderCrimeScene crimeScene);

    @Override
    void clearCrimeScene();
}
