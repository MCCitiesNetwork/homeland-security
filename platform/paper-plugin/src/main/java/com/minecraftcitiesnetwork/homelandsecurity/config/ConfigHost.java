package com.minecraftcitiesnetwork.homelandsecurity.config;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.concurrent.CompletableFuture;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the config feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface ConfigHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull InvestigationScannerLocations investigationScannerLocations();

    boolean isInvestigationManagerReady();

    @NotNull JailingManager jailingManager();

    @NotNull CompletableFuture<Void> reloadHomelandSecurity();

    void reloadTools();

    @NotNull ToolRegistry toolRegistry();
}
