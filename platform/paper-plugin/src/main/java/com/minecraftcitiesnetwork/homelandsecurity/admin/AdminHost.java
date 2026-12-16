package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FirearmIntegration;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigHost;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * What the admin feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface AdminHost extends CommandHost, ConfigHost, DialogHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    /** The same plugin, as the investigation feature sees it. */
    @NotNull InvestigationHost investigationHost();

    /** The same plugin, as the jail feature sees it. */
    @NotNull JailHost jailHost();

    @NotNull AdminToolsMenuSettings adminToolsMenuConfig();

    @NotNull ConfigManager configManager();

    @NotNull DialogStyle dialogStyle();

    @NotNull Optional<CaseRecordEraser> findCaseRecordEraser();

    @NotNull Optional<FineDebts> findFineDebts();

    @NotNull FirearmIntegration firearmIntegration();

    @NotNull InvestigationScannerLocations investigationScannerLocations();

    boolean isInvestigationManagerReady();

    @NotNull JailMenuConfigProvider jailMenuConfigProvider();

    @NotNull JailNotificationService jailNotificationService();

    @NotNull JailingManager jailingManager();

    @NotNull MinigameListMenuSettings minigameListMenuConfig();

    @NotNull MinigameManager minigameManager();

    @NotNull PayoutService payoutService();

    @NotNull PendingWeaponHits pendingWeaponHits();

    @NotNull PlayerRecordManager playerRecordManager();

    @NotNull PoliceRegionManager policeRegionManager();

    @NotNull RemoveScannerConfirmMenuSettings removeScannerConfirmMenuConfig();

    @NotNull ScannerListMenuSettings scannerListMenuConfig();

    @NotNull ShotIntentPipeline shotIntentPipeline();

    @NotNull ShotsMenuSettings shotsMenuConfig();
}
