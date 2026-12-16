package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import org.jetbrains.annotations.NotNull;

public interface MurderCrime extends Crime<MurderVictim, MurderPerpetrator> {

    @NotNull FightDto fight();

}
