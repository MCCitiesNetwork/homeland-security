package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface MurderInvestigation extends Investigation<MurderVictim, MurderPerpetrator> {
    boolean isCorpse(@NotNull Corpse<?> corpse);

    @NotNull Corpse<?> getCorpse();

    /**
     * @return fight snapshot associated with this murder investigation.
     */
    @NotNull FightDto getFight();

    @Override
    @NotNull MurderInvestigationDto toDto();

    @Override
    @NotNull Optional<MurderCrimeScene> getCrimeScene();

    void setCrimeScene(@NotNull MurderCrimeScene crimeScene);

    @Override
    void clearCrimeScene();
}
