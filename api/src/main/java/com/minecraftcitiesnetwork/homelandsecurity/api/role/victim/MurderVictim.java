package com.minecraftcitiesnetwork.homelandsecurity.api.role.victim;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.DeathCause;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.Attacker;
import org.jetbrains.annotations.NotNull;

public interface MurderVictim extends Victim, Attacker {

    @NotNull Corpse<EntityCorpseDto> corpse();

    @NotNull DeathCause deathCause();

}
