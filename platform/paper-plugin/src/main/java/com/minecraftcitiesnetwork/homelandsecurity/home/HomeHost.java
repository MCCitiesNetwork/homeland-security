package com.minecraftcitiesnetwork.homelandsecurity.home;

import com.minecraftcitiesnetwork.homelandsecurity.admin.AdminHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelHost;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyHost;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;
import com.minecraftcitiesnetwork.homelandsecurity.settings.SettingsHost;
import java.util.Optional;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the home feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface HomeHost extends AdminHost, CommandHost, DialogHost, DuelHost, EmergencyHost, InvestigationHost, RecordHost, SettingsHost {

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    @NotNull DialogStyle dialogStyle();

    @NotNull EmergencyManager emergencyManager();

    @NotNull Optional<FineDebts> findFineDebts();

    @NotNull Optional<InvestigationManager> findInvestigationManager();

    @NotNull Optional<RecordVoider> findRecordVoider();

    @NotNull HomeMenuSettings homeMenuConfig();

    @NotNull PayoutService payoutService();

    @NotNull PlayerRecordManager playerRecordManager();
}
