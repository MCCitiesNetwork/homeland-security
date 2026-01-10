package net.democracycraft.homelandSecurity.api.gameplay.crime;

import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.Victim;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;

import java.util.List;

public interface Crime<VictimType extends Victim, PerpetratorType extends Perpetrator> {

    KeyedDescribable getDescribable();

    List<PerpetratorType> getPerpetrators();

    VictimType getVictim();
}
