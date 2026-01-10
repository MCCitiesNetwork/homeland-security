package net.democracycraft.homelandSecurity.api.gameplay.crime;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import org.jetbrains.annotations.NotNull;

public interface MurderCrime extends Crime<MurderVictim, MurderPerpetrator> {

    @NotNull FightDto getFight();

}
