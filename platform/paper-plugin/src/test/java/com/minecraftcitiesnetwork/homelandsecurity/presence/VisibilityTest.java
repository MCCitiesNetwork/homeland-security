package com.minecraftcitiesnetwork.homelandsecurity.presence;

import com.minecraftcitiesnetwork.homelandsecurity.api.presence.PresenceFilter;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

/** Who counts as online to whom, once a plugin such as Vanish hides players. */
class VisibilityTest {

    private final Server server = Mockito.mock(Server.class);
    private final Player viewer = online("Viewer");
    private final Player target = online("Target");

    private Player online(String name) {
        UUID id = UUID.randomUUID();
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(id)).thenReturn(player);
        Mockito.when(server.getPlayerExact(name)).thenReturn(player);
        return player;
    }

    @Test
    @DisplayName("with no filter everybody online is seen, and nobody offline is")
    void noFilter() {
        Visibility visibility = new Visibility(server, List::of);

        Assertions.assertThat(visibility.isHidden(target.getUniqueId())).isFalse();
        Assertions.assertThat(visibility.find(viewer, target.getUniqueId())).contains(target);
        Assertions.assertThat(visibility.find(viewer, UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("a hidden player is offline to a viewer who cannot see them, by id and by name, and online to one who can")
    void hiddenFromSome() {
        HidingFilter filter = new HidingFilter();
        filter.hide(target.getUniqueId());
        Player staff = online("Staff");
        filter.letSee(staff.getUniqueId());
        Visibility visibility = new Visibility(server, () -> List.of(filter));

        Assertions.assertThat(visibility.isHidden(target.getUniqueId())).isTrue();
        Assertions.assertThat(visibility.find(viewer, target.getUniqueId())).isEmpty();
        Assertions.assertThat(visibility.findExact(viewer, "Target")).isEmpty();
        Assertions.assertThat(visibility.find(staff, target.getUniqueId())).contains(target);
        Assertions.assertThat(visibility.findExact(staff, "Target")).contains(target);
    }

    @Test
    @DisplayName("a hidden player always finds themselves, and the console finds everybody")
    void selfAndConsole() {
        HidingFilter filter = new HidingFilter();
        filter.hide(target.getUniqueId());
        Visibility visibility = new Visibility(server, () -> List.of(filter));

        Assertions.assertThat(visibility.canSee(target, target)).isTrue();
        Assertions.assertThat(visibility.findExact(Mockito.mock(ConsoleCommandSender.class), "Target")).contains(target);
    }

    @Test
    @DisplayName("with several filters one is enough to hide a player")
    void severalFilters() {
        HidingFilter hiding = new HidingFilter();
        hiding.hide(target.getUniqueId());
        Visibility visibility = new Visibility(server, () -> List.of(new HidingFilter(), hiding));

        Assertions.assertThat(visibility.isHidden(target.getUniqueId())).isTrue();
        Assertions.assertThat(visibility.canSee(viewer, target)).isFalse();
    }

    @Test
    @DisplayName("the filters are the ones registered with the server's services when it is asked")
    void readsTheServices() {
        ServicesManager services = Mockito.mock(ServicesManager.class);
        Mockito.when(server.getServicesManager()).thenReturn(services);
        Visibility visibility = Visibility.of(server);
        Assertions.assertThat(visibility.canSee(viewer, target)).isTrue();

        HidingFilter filter = new HidingFilter();
        filter.hide(target.getUniqueId());
        Mockito.when(services.getRegistrations(PresenceFilter.class)).thenReturn(List.of(new RegisteredServiceProvider<>(
                PresenceFilter.class, filter, ServicePriority.Normal, Mockito.mock(Plugin.class))));

        Assertions.assertThat(visibility.canSee(viewer, target)).isFalse();
    }
}
