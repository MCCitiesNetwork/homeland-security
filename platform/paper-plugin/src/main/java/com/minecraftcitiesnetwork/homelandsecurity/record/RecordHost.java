package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.economy.PayoutService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerTrackingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandHost;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogHost;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelHost;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightLimits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailMenuConfigProvider;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderService;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitManager;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitSettings;
import com.minecraftcitiesnetwork.homelandsecurity.profile.AccountLookups;
import com.minecraftcitiesnetwork.homelandsecurity.record.audit.AuditEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.board.WantedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.AdjustSentenceMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerActionConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileCasesMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerLookupMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.DeleteVoidedCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.RecordVoider;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.ReinstateVoidConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidCaseConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidChargeConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidDetailMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidHeadingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.voiding.VoidedListMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.DeleteChargeConfirmMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedEntryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMenuSettings;
import com.minecraftcitiesnetwork.homelandsecurity.settings.KillConsentManager;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * What the record feature asks of the plugin that hosts it.
 * <p>
 * A class here takes this, never the plugin class: it can then be built with a fake, and what it
 * depends on is written down. Every call reads the plugin as it is at that moment, so a config
 * swapped by a reload, or a manager built late, is seen as before.
 */
public interface RecordHost extends CommandHost, DialogHost, DuelHost {

    /** The jail settings, read each time: {@code /hs reload} swaps them. */
    @NotNull JailingSettings jailingConfig();

    /** The plugin itself, for the scheduler, a listener or a key. */
    @NotNull Plugin plugin();

    /** The same plugin, as the fine feature sees it. */
    @NotNull FineHost fineHost();

    /** The same plugin, as the investigation feature sees it. */
    @NotNull InvestigationHost investigationHost();

    /** The same plugin, as the jail feature sees it. */
    @NotNull JailHost jailHost();

    @NotNull AccountLookups accountLookups();

    @NotNull AdjustSentenceMenuSettings adjustSentenceMenuConfig();

    @NotNull AuditEntryMenuSettings auditEntryMenuConfig();

    @NotNull CriminalRecordMenuSettings criminalRecordMenuConfig();

    @NotNull DeleteChargeConfirmMenuSettings deleteChargeConfirmMenuConfig();

    @NotNull DeleteVoidedCaseConfirmMenuSettings deleteVoidedCaseConfirmMenuConfig();

    @NotNull DialogStyle dialogStyle();

    @NotNull Supplier<FightLimits> fightLimits();

    @NotNull FightManager fightManager();

    @NotNull Optional<CaseRecordEraser> findCaseRecordEraser();

    @NotNull Optional<FineDebts> findFineDebts();

    @NotNull Optional<InvestigationManager> findInvestigationManager();

    @NotNull Optional<JailingManager> findJailingManager();

    @NotNull Optional<KillLimitSettings> findKillLimitConfig();

    @NotNull Optional<KillLimitManager> findKillLimitManager();

    @NotNull Optional<RecordVoider> findRecordVoider();

    @NotNull Optional<SurrenderService> findSurrenderService();

    @NotNull HomelandDatabase homelandDatabase();

    @NotNull InvestigationManagerImp investigationManager();

    boolean isPlayerRecordManagerReady();

    @NotNull JailMenuConfigProvider jailMenuConfigProvider();

    @NotNull KillConsentManager killConsentManager();

    @NotNull MurderInvestigationPersistenceService murderInvestigationPersistence();

    @NotNull MyStatusMenuSettings myStatusMenuConfig();

    @NotNull PayoutService payoutService();

    @NotNull PlayerActionConfirmMenuSettings playerActionConfirmMenuConfig();

    @NotNull PlayerFileCasesMenuSettings playerFileCasesMenuConfig();

    @NotNull PlayerFileMenuSettings playerFileMenuConfig();

    @NotNull PlayerLookupMenuSettings playerLookupMenuConfig();

    @NotNull PlayerRecordManager playerRecordManager();

    @NotNull PlayerTrackingManager playerTrackingManager();

    @NotNull PoliceRecordMenuSettings policeRecordMenuConfig();

    @NotNull PoliceRegionManager policeRegionManager();

    @NotNull ProfileService profileService();

    @NotNull RecordInvestigationEntryMenuSettings recordInvestigationEntryMenuConfig();

    @NotNull RecordInvestigationListMenuSettings recordInvestigationListMenuConfig();

    @NotNull ReinstateVoidConfirmMenuSettings reinstateVoidConfirmMenuConfig();

    @NotNull VoidCaseConfirmMenuSettings voidCaseConfirmMenuConfig();

    @NotNull VoidChargeConfirmMenuSettings voidChargeConfirmMenuConfig();

    @NotNull VoidDetailMenuSettings voidDetailMenuConfig();

    @NotNull VoidHeadingSettings voidHeadingConfig();

    @NotNull VoidedListMenuSettings voidedListMenuConfig();

    @NotNull WantedCreateMenuSettings wantedCreateMenuConfig();

    @NotNull WantedEntryMenuSettings wantedEntryMenuConfig();

    @NotNull WantedLevelHistoryMenuSettings wantedLevelHistoryMenuConfig();

    @NotNull WantedListMenuSettings wantedListMenuConfig();
}
