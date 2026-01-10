package net.democracycraft.homelandSecurity.api.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import org.jetbrains.annotations.NotNull;

public interface MurderInvestigation extends Investigation<MurderVictim, MurderPerpetrator> {
    boolean isCorpse(@NotNull Corpse<?> corpse);

    /**
     * @return fight snapshot associated with this murder investigation.
     */
    @NotNull FightDto getFight();

    @Override
    @NotNull MurderInvestigationDto toDto();
}
