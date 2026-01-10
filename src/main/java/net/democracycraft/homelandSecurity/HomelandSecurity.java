package net.democracycraft.homelandSecurity;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import net.democracycraft.democracyLib.api.DemocracyLibApi;
import net.democracycraft.democracyLib.api.config.github.GitHubGistConfiguration;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.FightManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.*;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.BrushablePacketListener;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.brushable.PacketBrushableManagerImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseService;
import net.democracycraft.homelandSecurity.internal.util.database.MySQLManager;
import net.democracycraft.homelandSecurity.internal.util.database.repo.InvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MySqlInvestigationPersistenceService;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class HomelandSecurity extends JavaPlugin implements HomelandSecurityApi {

    private static HomelandSecurity instance = null;

    private InvestigationManager investigationManager;

    private PacketBrushableManager packetBrushableManager;

    private MojangService<HomelandSecurity> mojangService;

    private PacketEventsAPI<?> packetEventsAPI;

    private MySQLManager mySQLManager;

    private DatabaseService databaseService;

    private FightManager fightManager;

    private ProjectileShotListener projectileShotListener;

    private DemocracyLibApi democracyApi;

    @Override
    public void onLoad() {
        instance = this;
        packetBrushableManager = new PacketBrushableManagerImp();
        packetEventsAPI = SpigotPacketEventsBuilder.build(this);
        PacketEvents.setAPI(packetEventsAPI);
        packetEventsAPI.load();
        packetEventsAPI.getEventManager().registerListener(new BrushablePacketListener(packetBrushableManager));

        investigationManager = new InvestigationManagerImp();
        fightManager = new FightManagerImp();
    }

    private void registerListeners(Listener... listeners) {
        for (Listener listener : listeners) {
            getServer().getPluginManager().registerEvents(listener, this);
        }

    }

    @Override
    public void onEnable() {
        democracyApi = DemocracyLibApi.instance(this, true);
        mojangService = democracyApi.getMojangService(this);
        getLogger().info("HomelandSecurity plugin enabled!");

        // Listeners

        projectileShotListener = new ProjectileShotListener(fightManager);

        registerListeners(
                projectileShotListener,
                new DamageRecordListener(fightManager, projectileShotListener),
                new DeathInvestigationListener(fightManager),
                new BrushableDebugChatListener(this)
        );

        // --- Database bootstrap
        saveDefaultConfig();
        FileConfiguration cfg = getConfig();
        boolean dbEnabled = cfg.getBoolean("mysql.enabled", true);

        if (!dbEnabled) {
            getLogger().warning("MySQL is disabled via config (mysql.enabled=false). Persistence is disabled.");
        } else {
            mySQLManager = MySQLManager.fromConfig(this);
            mySQLManager.setupDatabase();
            databaseService = new DatabaseService(mySQLManager);

            final MySqlInvestigationPersistenceService persistence;

            // Wire persistence immediately so early investigations are not lost.
            if (investigationManager instanceof InvestigationManagerImp imp) {
                persistence = new MySqlInvestigationPersistenceService(mySQLManager, databaseService);
                imp.setPersistence(persistence);
                getLogger().info("Persistence wired into InvestigationManager.");
            } else {
                persistence = new MySqlInvestigationPersistenceService(mySQLManager, databaseService);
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
    }

    @NotNull
    public static HomelandSecurity getInstance() {
        if(instance == null){
            throw new IllegalStateException("PacketEventsAPI is not initialized yet.");
        }
        return instance;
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
    @NotNull
    public PacketEventsAPI<?> getPacketEventsAPI() {
        if(packetEventsAPI == null){
            throw new IllegalStateException("PacketEventsAPI is not initialized yet.");
        }
        return packetEventsAPI;
    }

    @Override
    public @NotNull PacketBrushableManager getPacketBrushableManager() {
        if(packetBrushableManager == null){
            packetBrushableManager = new PacketBrushableManagerImp();
        }
        return packetBrushableManager;
    }

    @Override
    public @NotNull InvestigationManager getInvestigationManager() {
        if(investigationManager == null){
            investigationManager = new InvestigationManagerImp();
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

    public ProjectileShotListener getProjectileShotListener() {
        return projectileShotListener;
    }
}
