package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.admin.AuditAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ConfigAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.DebtAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.InvestigationAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.JailAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.MinigameAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ReleaseAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ReloadCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ScannerAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.SearchCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.SentenceAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.ShotsAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.admin.WantedAdminCommand;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelCommand;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyCallsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyCommand;
import com.minecraftcitiesnetwork.homelandsecurity.fine.DebtCommand;
import com.minecraftcitiesnetwork.homelandsecurity.home.HomeCommand;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.InvestigationCommand;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.step.StepsCommand;
import com.minecraftcitiesnetwork.homelandsecurity.jail.bail.BailCommand;
import com.minecraftcitiesnetwork.homelandsecurity.jail.processing.ProcessingCommand;
import com.minecraftcitiesnetwork.homelandsecurity.jail.SentenceCommand;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderCommand;
import com.minecraftcitiesnetwork.homelandsecurity.record.MyStatusMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.OutstandingDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileCommand;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordCommand;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.TrackCommand;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedCommand;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.CaseAuditor;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayCommand;
import com.minecraftcitiesnetwork.homelandsecurity.settings.ConsentCommand;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceCommand;
import com.minecraftcitiesnetwork.homelandsecurity.settings.SettingsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolCommand;
import org.jetbrains.annotations.NotNull;

/**
 * Every command of the plugin, added to one {@link CommandRegistration} in the order the plugin
 * registers them. The plugin class calls it once while enabling; a test calls it to build the same
 * trees and help lines without a server.
 */
public final class HomelandSecurityCommands {

    private HomelandSecurityCommands() {
    }

    /**
     * @param auditor what {@code /hs admin audit} runs
     */
    public static void registerAll(@NotNull CommandRegistration commands, @NotNull CommandTreeHost plugin, @NotNull CaseAuditor auditor) {
        HomeCommand.register(commands, plugin);
        HelpCommand.register(commands, plugin);
        ReloadCommand.register(commands, plugin);
        ToolCommand.register(commands, plugin);
        ProcessingCommand.register(commands, plugin);
        TrackCommand.register(commands, plugin);
        PerformanceCommand.register(commands, plugin);
        ConsentCommand.register(commands, plugin);
        DuelCommand.register(commands, plugin);
        StepsCommand.register(commands, plugin);
        ScreenCommand.register(commands, plugin, "settings",
                "Change your step action bar, consent and performance mode",
                MessageKeys.SETTINGS_PLAYERS_ONLY, SettingsMenu::open);
        RecordCommand.register(commands, plugin);
        ScreenCommand.register(commands, plugin, "me", HomelandSecurityPermission.RECORD_CRIMINAL_SELF,
                "Shows your wanted points, fines, kill counts and consent",
                MessageKeys.STATUS_PLAYERS_ONLY, MyStatusMenu::open);
        SearchCommand.register(commands, plugin);
        ScreenCommand.register(commands, plugin, "voided", VoidedListMenu.PERMISSION,
                "Opens the list of voided cases and charges",
                MessageKeys.VOIDED_PLAYERS_ONLY, VoidedListMenu::open);
        ReplayCommand.register(commands, plugin);
        WantedCommand.register(commands, plugin);
        InvestigationCommand.register(commands, plugin);
        BailCommand.register(commands, plugin);
        SurrenderCommand.register(commands, plugin);
        SentenceCommand.register(commands, plugin);
        DebtCommand.register(commands, plugin);
        ScreenCommand.register(commands, plugin, "debts", OutstandingDebtsMenu.PERMISSION,
                "Opens the list of every fine still owed",
                MessageKeys.DEBT_PLAYERS_ONLY, OutstandingDebtsMenu::open);
        PlayerFileCommand.register(commands, plugin);
        EmergencyCommand.register(commands, plugin);
        ScreenCommand.registerForAny(commands, plugin, "calls", EmergencyCallsMenu.PERMISSIONS,
                "Opens the list of unanswered emergency calls",
                MessageKeys.EMERGENCY_MENU_PLAYERS_ONLY, EmergencyCallsMenu::open);

        InvestigationAdminCommand.register(commands, plugin);
        MinigameAdminCommand.register(commands, plugin);
        ConfigAdminCommand.register(commands, plugin);
        ShotsAdminCommand.register(commands, plugin);
        AuditAdminCommand.register(commands, plugin, auditor);
        ScannerAdminCommand.register(commands, plugin);
        WantedAdminCommand.register(commands, plugin);
        DebtAdminCommand.register(commands, plugin);
        SentenceAdminCommand.register(commands, plugin);
        JailAdminCommand.register(commands, plugin);
        ReleaseAdminCommand.register(commands, plugin);
    }
}
