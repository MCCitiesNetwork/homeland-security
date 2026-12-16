package com.minecraftcitiesnetwork.homelandsecurity.settings;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightLimits;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the settings feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface SettingsHost extends DialogHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull DialogStyle dialogStyle();

    @NotNull Supplier<FightLimits> fightLimits();

    @NotNull FightManager fightManager();

    @NotNull Optional<DetectiveStepManager> findDetectiveStepManager();

    @NotNull KillConsentManager killConsentManager();

    @NotNull PerformanceModeManager performanceModeManager();

    @NotNull SettingsMenuSettings settingsMenuConfig();
}
