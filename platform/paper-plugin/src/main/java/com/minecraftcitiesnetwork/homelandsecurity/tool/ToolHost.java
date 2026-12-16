package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.ToolNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.InvestigationScannerToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.ScannerAnalysisSettings;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.MagnifiedGlassConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerMainMenuSettings;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the tool feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface ToolHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull BatonToolConfig batonToolConfig();

    @NotNull CrimeSceneManager crimeSceneManager();

    @NotNull DialogStyle dialogStyle();

    @NotNull HandCuffsConfig handCuffsConfig();

    @NotNull InvestigationAccessHelper investigationAccessHelper();

    @NotNull InvestigationManager investigationManager();

    @NotNull InvestigationScannerLocations investigationScannerLocations();

    @NotNull InvestigationScannerMainMenuSettings investigationScannerMainMenuConfig();

    @NotNull InvestigationScannerToolConfig investigationScannerToolConfig();

    @NotNull JailingManager jailingManager();

    @NotNull MagnifiedGlassConfig magnifiedGlassConfig();

    @NotNull MinigameManager minigameManager();

    @NotNull PepperSprayToolConfig pepperSprayToolConfig();

    @NotNull ScannerAnalysisSettings scannerAnalysisConfig();

    @NotNull TaserToolConfig taserToolConfig();

    @NotNull ToolNotificationService toolNotificationService();

    @NotNull ToolRegistry toolRegistry();
}
