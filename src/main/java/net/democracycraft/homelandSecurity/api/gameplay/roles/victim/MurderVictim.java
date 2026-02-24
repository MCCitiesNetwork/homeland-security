package net.democracycraft.homelandSecurity.api.gameplay.roles.victim;

import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.death.cause.DeathCause;
import net.democracycraft.homelandSecurity.api.gameplay.roles.Attacker;
import org.jetbrains.annotations.NotNull;

public interface MurderVictim extends Victim, Attacker {

    @NotNull Corpse<EntityCorpseDto> getCorpse();

    @NotNull DeathCause getDeathCause();

}
