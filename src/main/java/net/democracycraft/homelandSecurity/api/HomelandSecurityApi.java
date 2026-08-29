package net.democracycraft.homelandSecurity.api;

import com.github.retrooper.packetevents.PacketEventsAPI;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailProcessingManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionManager;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeSceneManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.api.service.EmergencyManager;
import net.democracycraft.homelandSecurity.api.service.NexoService;
import net.democracycraft.homelandSecurity.api.service.RegionService;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.BrushableAdapterConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.InvestigationScannerToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.BatonToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.HandCuffsConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.PepperSprayToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.item.TaserToolConfig;
import net.democracycraft.homelandSecurity.internal.data.config.emergency.EmergencyTargetingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.ClueCollector;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.DrivenItemClueManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game.GeneratedClueSearchInitMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationMenuConfigProvider;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.GeneratedCriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.GeneratedPoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedInvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.GeneratedItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.InvestigationScannerLocations;
import org.jetbrains.annotations.NotNull;

public interface HomelandSecurityApi {

    @NotNull DrivenItemClueManager getDrivenItemClueManager();

    @NotNull PacketBrushableManager getPacketBrushableManager();

    @NotNull InvestigationManager getInvestigationManager();

    @NotNull MojangService<HomelandSecurity> getMojangService();

    /** Database manager for persistence operations. */
    @NotNull MySQLManager getMySQLManager();

    @NotNull FightManager getFightManager();

    @NotNull ClueCollector getClueCollector();

    @NotNull MurderInvestigationFactory getMurderInvestigationFactory();

    @NotNull PacketEventsAPI<?> getPacketEventsAPI();

    static @NotNull HomelandSecurityApi getInstance() {
        return HomelandSecurity.getInstance();
    }

    @NotNull NPCManager getNPCManager();

    @NotNull PepperSprayToolConfig getPepperSprayToolConfig();

    @NotNull BrushableAdapterConfig getBrushableAdapterConfig();

    @NotNull MurderCrimeSceneConfig getMurderCrimeSceneConfig();

    @NotNull ToolRegistry getToolRegistry();

    @NotNull InvestigationMenuConfigProvider getInvestigationMenuConfigProvider();

    @NotNull HandCuffsConfig getHandCuffsConfig();

    @NotNull BatonToolConfig getBatonToolConfig();

    @NotNull TaserToolConfig getTaserToolConfig();

    @NotNull InvestigationScannerToolConfig getInvestigationScannerToolConfig();

    @NotNull InvestigationScannerLocations getInvestigationScannerLocations();

    @NotNull GeneratedClueSearchInitMenuConfig getClueSearchInitMenuConfig();

    @NotNull GeneratedItemClueScannerMenuConfig getItemClueScannerMenuConfig();

    @NotNull GeneratedInvestigationScannerMainMenuConfig getInvestigationScannerMainMenuConfig();

    @NotNull GeneratedPoliceRecordMenuConfig getPoliceRecordMenuConfig();

    @NotNull GeneratedCriminalRecordMenuConfig getCriminalRecordMenuConfig();

    @NotNull PlayerRecordManager getPlayerRecordManager();

    @NotNull RegionService getRegionService();

    @NotNull PoliceRegionManager getPoliceRegionManager();

    @NotNull JailingManager getJailingManager();

    @NotNull CrimeSceneManager getCrimeSceneManager();

    @NotNull EmergencyManager getEmergencyManager();

    @NotNull EmergencyTargetingConfig getEmergencyTargetingConfig();

    @NotNull InvestigationProgressManager getInvestigationProgressManager();

    @NotNull NexoService getNexoService();

    @NotNull JailProcessingManager getJailProcessingManager();


}
