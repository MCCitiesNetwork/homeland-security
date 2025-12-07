package net.democracycraft.homelandSecurity;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import net.democracycraft.vault.VaultStoragePlugin;
import net.democracycraft.vault.api.service.MojangService;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

public class HomelandSecurity extends JavaPlugin {

    private static HomelandSecurity instance = null;

    private MojangService mojangService;

    private  PacketEventsAPI<@NotNull Plugin> packetEventsAPI;

    @Override
    public void onLoad() {
        packetEventsAPI = SpigotPacketEventsBuilder.build(this);
        packetEventsAPI.getSettings().reEncodeByDefault(true)
                .checkForUpdates(false)
                .bStats(false);

        PacketEvents.setAPI(packetEventsAPI);

        packetEventsAPI.load();
    }

    @Override
    public void onEnable() {
        instance = this;
        getLogger().info("HomelandSecurity plugin enabled!");

        mojangService = VaultStoragePlugin.getInstance().getMojangService();
        // Plugin startup logic here
    }

    @Override
    public void onDisable() {
        getLogger().info("HomelandSecurity plugin disabled!");
        // Plugin shutdown logic here
    }

    @Nullable
    public static HomelandSecurity getInstance() {
        return instance;
    }

    @Nullable
    public MojangService getMojangService() {
        return mojangService;
    }
}
