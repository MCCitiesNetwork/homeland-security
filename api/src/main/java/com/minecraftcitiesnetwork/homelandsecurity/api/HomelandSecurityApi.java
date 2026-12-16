package com.minecraftcitiesnetwork.homelandsecurity.api;

import com.github.retrooper.packetevents.PacketEventsAPI;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailProcessingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationFactory;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.nexo.NexoService;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import org.jetbrains.annotations.NotNull;

/**
 * What another plugin may ask HomelandSecurity for: its managers and services, by their contracts.
 * <p>
 * The plugin registers this with the server's services once it has finished starting: after its
 * configs, its database and every manager below exist. That is after the server has started
 * ticking, and after {@code ServerLoadEvent}, so the service is absent while HomelandSecurity is
 * starting, absent when it failed to start, and gone once it is disabled. A server that runs without
 * its database ({@code mysql.enabled: false}) has no records, so it never registers this. Do not
 * look it up once in your own {@code onEnable}. Look it up where you use it, or listen for Bukkit's
 * {@code ServiceRegisterEvent}, which the server fires when the service is registered.
 * <pre>{@code
 * HomelandSecurityApi api = Bukkit.getServicesManager().load(HomelandSecurityApi.class);
 * if (api == null) {
 *     return; // not installed, still starting, or it failed to start
 * }
 * }</pre>
 * Every getter is safe to call once the service is there.
 * <p>
 * Every method here is a getter that takes no argument: the plugin asks each one before it registers
 * the service, and a test holds that none takes one.
 * <p>
 * Nothing here hands out a config object. Managers and services are handed out as interfaces. The
 * value types they carry are published too, so a constructor or method of one is part of this
 * contract. A plain value is a record named for what it is, such as {@code TimestampDto} or
 * {@code JailHistoryDto}. A value with kinds the rules tell apart, an attack or a clue, is an
 * interface with a class beside it, such as {@code WeaponAttackDto} and {@code RecordedWeaponAttack}.
 */
public interface HomelandSecurityApi {

    @NotNull PacketBrushableManager packetBrushableManager();

    @NotNull InvestigationManager investigationManager();

    /** Names and skins for every kind of account, Java and Bedrock alike. */
    @NotNull ProfileService profileService();

    @NotNull FightManager fightManager();

    @NotNull MurderInvestigationFactory murderInvestigationFactory();

    @NotNull PacketEventsAPI<?> packetEventsAPI();

    @NotNull NPCManager npcManager();

    @NotNull ToolRegistry toolRegistry();

    @NotNull PlayerRecordManager playerRecordManager();

    @NotNull RegionService regionService();

    @NotNull PoliceRegionManager policeRegionManager();

    @NotNull JailingManager jailingManager();

    @NotNull CrimeSceneManager crimeSceneManager();

    @NotNull EmergencyManager emergencyManager();

    @NotNull InvestigationProgressManager investigationProgressManager();

    @NotNull NexoService nexoService();

    @NotNull JailProcessingManager jailProcessingManager();

}
