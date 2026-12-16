package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import java.util.Optional;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the replay feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface ReplayHost extends CommandHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull DialogStyle dialogStyle();

    @NotNull Optional<ReplayManager> findReplayManager();

    boolean isInvestigationManagerReady();

    boolean isReplayManagerReady();

    @NotNull ReplaySettings replayConfig();

    @NotNull ReplayManager replayManager();

    @NotNull ReplaySettingsMenuSettings replaySettingsMenuConfig();
}
