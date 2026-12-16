package com.minecraftcitiesnetwork.homelandsecurity.api;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.jetbrains.annotations.NotNull;

public interface HomelandSecurityGameplayService {

    @NotNull InvestigationManager investigationManager();
}
