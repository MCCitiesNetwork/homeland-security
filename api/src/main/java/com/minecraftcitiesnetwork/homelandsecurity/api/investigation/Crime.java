package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.Perpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.Victim;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public interface Crime<VictimType extends Victim, PerpetratorType extends Perpetrator> {

    @NotNull KeyedDescribable describable();

    @NotNull List<PerpetratorType> perpetrators();

    @NotNull VictimType victim();
}
