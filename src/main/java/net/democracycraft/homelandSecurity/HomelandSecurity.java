package net.democracycraft.homelandSecurity;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import net.democracycraft.democracyLib.api.DemocracyLibApi;
import net.democracycraft.democracyLib.api.config.ConfigFactory;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.NPCManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigFolder;
import net.democracycraft.homelandSecurity.internal.data.config.game.*;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.GeneratedMurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.data.config.management.ClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.data.config.management.GeneratedClueCollectorConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.corpse.CorpseInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.NPCInteractionListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.npc.PacketNPCInteractListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene.AsyncCrimeSceneListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.*;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.BrushablePacketListener;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationMenuConfigProvider;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.GeneratedInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.GeneratedInvestigationDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.GeneratedInvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.GeneratedInvestigationSuspectListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableManagerImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseService;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MySqlInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigationFactory;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationFactoryImp;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.io.File;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi {

    private NPCManager npcManager;

    private static HomelandSecurity instance = null;

    private InvestigationManager investigationManager;

    private ClueCollector clueCollector;

    private PacketBrushableManager packetBrushableManager;

    private MojangService<HomelandSecurity> mojangService;

    private PacketEventsAPI<?> packetEventsAPI;

    private MySQLManager mySQLManager;

    private DatabaseService databaseService;

    private FightManager fightManager;

    private MurderInvestigationFactory murderInvestigationFactory;

    private DemocracyLibApi democracyApi;

    private DrivenItemClueManager drivenItemClueManager;

    private BrushableAdapterConfig brushableAdapterConfig;

    private MurderCrimeSceneConfig murderCrimeSceneConfig;

    private ToolRegistry toolRegistry;

    private InvestigationMenuConfigProvider investigationMenuConfigProvider;

    @Override
    public void onLoad() {
        instance = this;
        this.murderInvestigationFactory = new MurderInvestigationFactoryImp(this);
        packetBrushableManager = new PacketBrushableManagerImp();

        packetEventsAPI = SpigotPacketEventsBuilder.build(this);
        PacketEvents.setAPI(packetEventsAPI);
        packetEventsAPI.load();

        registerPacketListeners(
                new BrushablePacketListener(packetBrushableManager),
                new AsyncCrimeSceneListener(this),
                new PacketNPCInteractListener(this)
        );

        npcManager = new NPCManagerImp();
        investigationManager = new InvestigationManagerImp();
        fightManager = new FightManagerImp();
        drivenItemClueManager = new DrivenItemClueManager(this);
        this.toolRegistry = new ToolRegistryImp();
    }

    private void loadConfig() {
        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.CLUE_COLLECTOR.getFolder(this),
                                "clue-collector.yml"
                        ),
                        GeneratedClueCollectorConfig.class
                )
                .thenAccept(config ->
                        this.clueCollector = new ClueCollector(
                                this,
                                new ClueCollectorConfig(config)
                        )
                );

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.GAME_CONFIGS.getFolder(this),
                                "brushable-adapter-config.yml"
                        ),
                        GeneratedBrushableAdapterConfig.class
                )
                .thenAccept(config ->
                        this.brushableAdapterConfig = new BrushableAdapterConfig(config)
                );

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.GAME_CONFIGS.getFolder(this),
                                "murder-crime-scene-config.yml"
                        ),
                        GeneratedMurderCrimeSceneConfig.class
                )
                .thenAccept(config ->
                        this.murderCrimeSceneConfig = new MurderCrimeSceneConfig(config)
                );

        // Investigation Menu Configs
        this.investigationMenuConfigProvider = new InvestigationMenuConfigProvider(this);

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.INVESTIGATION_MENUS.getFolder(this),
                                "investigation-list-menu.yml"
                        ),
                        GeneratedInvestigationListMenuConfig.class
                )
                .thenAccept(config ->
                        this.investigationMenuConfigProvider.setInvestigationListMenuConfig(config)
                );

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.INVESTIGATION_MENUS.getFolder(this),
                                "investigation-detail-menu.yml"
                        ),
                        GeneratedInvestigationDetailMenuConfig.class
                )
                .thenAccept(config ->
                        this.investigationMenuConfigProvider.setInvestigationDetailMenuConfig(config)
                );

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.INVESTIGATION_MENUS.getFolder(this),
                                "investigation-clue-list-menu.yml"
                        ),
                        GeneratedInvestigationClueListMenuConfig.class
                )
                .thenAccept(config ->
                        this.investigationMenuConfigProvider.setInvestigationClueListMenuConfig(config)
                );

        ConfigFactory.loadOrCreateAsync(
                        new File(
                                ConfigFolder.INVESTIGATION_MENUS.getFolder(this),
                                "investigation-suspect-list-menu.yml"
                        ),
                        GeneratedInvestigationSuspectListMenuConfig.class
                )
                .thenAccept(config ->
                        this.investigationMenuConfigProvider.setInvestigationSuspectListMenuConfig(config)
                );
    }


    @Override
    public void onEnable() {

        democracyApi = DemocracyLibApi.instance(this, true);
        mojangService = democracyApi.getMojangService(this);
        getLogger().info("HomelandSecurity plugin enabled!");

        loadConfig();
        drivenItemClueManager.loadClues();

        // Listeners


        ProjectileShotListener projectileShotListener = new ProjectileShotListener(fightManager);

        registerListeners(
                projectileShotListener,
                new DamageRecordListener(fightManager, projectileShotListener),
                new DeathInvestigationListener(this),
                new BrushableDebugChatListener(this),
                new NPCInteractionListener(this),
                new CorpseInteractListener(this)
        );

        // --- Database bootstrap
        saveDefaultConfig();
        FileConfiguration fileConfiguration = getConfig();
        boolean dbEnabled = fileConfiguration.getBoolean("mysql.enabled", true);

        if (!dbEnabled) {
            getLogger().warning("MySQL is disabled via config (mysql.enabled=false). Persistence is disabled.");
        } else {
            mySQLManager = MySQLManager.fromConfig(this);
            mySQLManager.setupDatabase();
            databaseService = new DatabaseService(mySQLManager);

            final MySqlInvestigationPersistenceService persistence;

            // Wire persistence immediately so early investigations are not lost.
            if (investigationManager instanceof InvestigationManagerImp imp) {
                persistence = new MySqlInvestigationPersistenceService(mySQLManager, databaseService, this);
                imp.setPersistence(persistence);
                getLogger().info("Persistence wired into InvestigationManager.");
            } else {
                persistence = new MySqlInvestigationPersistenceService(mySQLManager, databaseService, this);
            }

            mySQLManager.runAsync(() -> {
                try {
                    DatabaseBootstrap.createTables(mySQLManager);
                    getLogger().info("Database tables are ready.");

                    persistence.loadAllAsync().exceptionally(throwable -> {
                        getLogger().log(java.util.logging.Level.SEVERE, "Failed to load investigations from database", throwable);
                        return null;
                    });
                } catch (Exception e) {
                    getLogger().log(java.util.logging.Level.SEVERE, "Failed to create database tables", e);
                }
            });
        }

        packetEventsAPI.init();
    }

    @Override
    public void onDisable() {
        getLogger().info("HomelandSecurity plugin disabled!");
        if(democracyApi != null){
            democracyApi.shutdown();
        }

        if (mySQLManager != null) {
            mySQLManager.disconnect();
        }

        packetBrushableManager.restoreAll();
    }


    private void registerPacketListeners(PacketListenerAbstract @NotNull ... listeners){
        for (PacketListenerAbstract listener : listeners) {
            packetEventsAPI.getEventManager().registerListener(listener);
        }
    }

    private void registerListeners(Listener @NonNull ... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }


    @NotNull
    public static HomelandSecurity getInstance() {
        if(instance == null){
            throw new IllegalStateException("HomelandSecurity is not initialized yet.");
        }
        return instance;
    }


    @Override
    public @NotNull NPCManager getNPCManager() {
        if(npcManager == null){
            npcManager = new NPCManagerImp();
        }
        return npcManager;
    }

    @Override
    public @NotNull BrushableAdapterConfig getBrushableAdapterConfig() {
        if (brushableAdapterConfig == null) {
            throw new IllegalStateException("BrushableAdapterConfig is not initialized yet.");
        }
        return brushableAdapterConfig;
    }

    @Override
    public @NotNull MurderCrimeSceneConfig getMurderCrimeSceneConfig() {
        if (brushableAdapterConfig == null) {
            throw new IllegalStateException("MurderCrimeSceneConfig is not initialized yet.");
        }
        return murderCrimeSceneConfig;
    }

    @Override
    public @NotNull ToolRegistry getToolRegistry() {
        if(toolRegistry == null){
            throw new IllegalStateException("ToolRegistry is not initialized yet.");
        }
        return toolRegistry;
    }

    @NotNull
    @Override
    public MojangService<HomelandSecurity> getMojangService() {
        if(mojangService == null){
            throw new IllegalStateException("MojangService is not initialized yet.");
        }
        return mojangService;
    }

    @Override
    public @NotNull ClueCollector getClueCollector() {
        if(clueCollector == null){
            throw new IllegalStateException("ClueCollector is not initialized yet.");
        }
        return clueCollector;
    }

    @Override
    public @NotNull MurderInvestigationFactory getMurderInvestigationFactory() {
        if(murderInvestigationFactory == null){
            throw new IllegalStateException("MurderInvestigationFactory is not initialized yet.");
        }
        return murderInvestigationFactory;
    }

    @Override
    @NotNull
    public PacketEventsAPI<?> getPacketEventsAPI() {
        if(packetEventsAPI == null){
            throw new IllegalStateException("PacketEventsAPI is not initialized yet.");
        }
        return packetEventsAPI;
    }

    @Override
    public @NotNull DrivenItemClueManager getDrivenItemClueManager() {
        return drivenItemClueManager;
    }

    @Override
    public @NotNull PacketBrushableManager getPacketBrushableManager() {
        if(packetBrushableManager == null){
            throw new IllegalStateException("PacketBrushableManager is not initialized yet.");
        }
        return packetBrushableManager;
    }

    @Override
    public @NotNull InvestigationManager getInvestigationManager() {
        if(investigationManager == null){
            throw new IllegalStateException("InvestigationManager is not initialized yet.");
        }
        return investigationManager;
    }

    @Override
    public @NotNull MySQLManager getMySQLManager() {
        if (mySQLManager == null) throw new IllegalStateException("MySQLManager is not initialized.");
        return mySQLManager;
    }

    public DatabaseService getDatabaseService() {
        if (databaseService == null) throw new IllegalStateException("DatabaseService is not initialized.");
        return databaseService;
    }

    @NotNull
    @Override
    public FightManager getFightManager() {
        if (fightManager == null) throw new IllegalStateException("FightManager is not initialized.");
        return fightManager;
    }

    @Override
    public @NotNull InvestigationMenuConfigProvider getInvestigationMenuConfigProvider() {
        if (investigationMenuConfigProvider == null) {
            throw new IllegalStateException("InvestigationMenuConfigProvider is not initialized yet.");
        }
        return investigationMenuConfigProvider;
    }

}
