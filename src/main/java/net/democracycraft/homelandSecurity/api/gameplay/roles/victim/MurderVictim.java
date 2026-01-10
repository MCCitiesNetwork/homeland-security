package net.democracycraft.homelandSecurity.api.gameplay.roles.victim;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.roles.MurderRole;

public interface MurderVictim extends Victim, MurderRole {

    Corpse<EntityCorpseDto> getCorpse();

    DeathCause getDeathCause();

}
