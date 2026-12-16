package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.profile.AccountLookups;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * What the command feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface CommandHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull AccountLookups accountLookups();

    /**
     * The names of the registered configs, for a command that names one. The manager itself is
     * not handed out here, since it reloads the plugin and every feature extends this host.
     */
    @NotNull List<String> configNames();

    @NotNull HelpSettings helpConfig();

    @NotNull HomelandDatabase homelandDatabase();

    @NotNull InvestigationManager investigationManager();
}
