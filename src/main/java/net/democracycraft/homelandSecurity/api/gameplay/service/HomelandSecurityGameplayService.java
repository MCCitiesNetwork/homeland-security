package net.democracycraft.homelandSecurity.api.gameplay.service;

import net.democracycraft.homelandSecurity.api.gameplay.death.cause.registry.DeathCauseRegistry;

public interface HomelandSecurityGameplayService {

    DeathCauseRegistry getDeathCauseRegistry();
}
