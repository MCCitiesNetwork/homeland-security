package net.democracycraft.homelandSecurity.api.gameplay.roles.victim;

import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;

public interface DeathVictim extends Victim{

    Corpse getCorpse();

    DeathCause getDeathCause();

}
