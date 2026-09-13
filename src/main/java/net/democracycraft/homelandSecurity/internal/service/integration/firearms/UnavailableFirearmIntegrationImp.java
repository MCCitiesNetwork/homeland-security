package net.democracycraft.homelandSecurity.internal.service.integration.firearms;

import net.democracycraft.homelandSecurity.api.service.FirearmIntegration;

/** No firearms plugin. Guns, if any, record as whatever the damage event says they are. */
public class UnavailableFirearmIntegrationImp implements FirearmIntegration {

    @Override
    public String pluginName() {
        return "none";
    }

    @Override
    public int shotsInFlight() {
        return 0;
    }
}
