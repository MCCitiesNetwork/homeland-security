package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;

/**
 * What the emergency feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface EmergencyHost extends DialogHost, InvestigationHost {

    @NotNull DialogStyle dialogStyle();

    @NotNull EmergencyCallsMenuSettings emergencyCallsMenuConfig();

    @NotNull EmergencyManager emergencyManager();

    /** The emergency manager, or empty until it has been built. */
    @NotNull Optional<EmergencyManager> findEmergencyManager();

    @NotNull EmergencyTargetingSettings emergencyTargetingConfig();

    @NotNull Optional<InvestigationManager> findInvestigationManager();

    @NotNull OwnDeathTargetResolver ownDeathTargetResolver();
}
