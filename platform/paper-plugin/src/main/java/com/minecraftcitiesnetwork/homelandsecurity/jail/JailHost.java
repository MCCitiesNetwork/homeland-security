package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.EconomyService;
import com.minecraftcitiesnetwork.homelandsecurity.api.guide.ProcessingGuideManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.BailService;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailProcessingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.notification.JailNotificationService;
import com.minecraftcitiesnetwork.homelandsecurity.notification.JailNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailConfig;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderService;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import java.util.Optional;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the jail feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface JailHost extends CommandHost, DialogHost {

    /** The jail settings, read each time: {@code /hs reload} swaps them. */
    @NotNull JailingSettings jailingConfig();

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    /** The same plugin, as the record feature sees it. */
    @NotNull RecordHost recordHost();

    @NotNull BailConfig bailConfig();

    @NotNull BailService bailService();

    @NotNull DialogStyle dialogStyle();

    @NotNull EconomyService economyService();

    @NotNull Optional<JailingManager> findJailingManager();

    @NotNull Optional<SurrenderService> findSurrenderService();

    @NotNull HomelandDatabase homelandDatabase();

    boolean isInvestigationManagerReady();

    @NotNull JailMenuConfigProvider jailMenuConfigProvider();

    @NotNull JailNotificationSettings jailNotificationConfig();

    @NotNull JailNotificationService jailNotificationService();

    @NotNull JailProcessingManager jailProcessingManager();

    @NotNull JailingManager jailingManager();

    @NotNull PlayerRecordManager playerRecordManager();

    @NotNull PoliceRegionManager policeRegionManager();

    @NotNull ProcessingGuideManager processingGuideManager();

    @NotNull ProfileService profileService();
}
