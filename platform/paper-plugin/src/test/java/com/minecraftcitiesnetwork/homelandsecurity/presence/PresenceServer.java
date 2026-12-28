package com.minecraftcitiesnetwork.homelandsecurity.presence;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.jetbrains.annotations.NotNull;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A mocked server with players online and one hiding filter registered, as Vanish registers its own. */
public final class PresenceServer {

    public final Server server = Mockito.mock(Server.class);
    public final Plugin plugin = Mockito.mock(Plugin.class);
    public final HidingFilter filter = new HidingFilter();
    private final List<Player> online = new ArrayList<>();

    public PresenceServer() {
        Mockito.when(plugin.getServer()).thenReturn(server);
        ServicesManager services = Mockito.mock(ServicesManager.class);
        Mockito.when(server.getServicesManager()).thenReturn(services);
        Mockito.when(services.getRegistrations(PresenceFilter.class)).thenReturn(List.of(new RegisteredServiceProvider<>(
                PresenceFilter.class, filter, ServicePriority.Normal, plugin)));
        Mockito.doReturn(online).when(server).getOnlinePlayers();
    }

    /** Somebody online, holding every permission. */
    public @NotNull Player join(@NotNull String name) {
        UUID id = UUID.randomUUID();
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getName()).thenReturn(name);
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        Mockito.when(server.getPlayer(id)).thenReturn(player);
        Mockito.when(server.getPlayerExact(name)).thenReturn(player);
        online.add(player);
        return player;
    }
}
