package net.democracycraft.homelandSecurity.api.gameplay.service;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import org.jetbrains.annotations.NotNull;

public interface HomelandSecurityGameplayService {

    @NotNull InvestigationManager getInvestigationManager();
}
