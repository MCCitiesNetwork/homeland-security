package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FirearmIntegration;
import org.jetbrains.annotations.NotNull;

/** No firearms plugin. Guns, if any, record as whatever the damage event says they are. */
public class UnavailableFirearmIntegrationImp implements FirearmIntegration {

    @Override
    public @NotNull String pluginName() {
        return "none";
    }

    @Override
    public int shotsInFlight() {
        return 0;
    }
}
