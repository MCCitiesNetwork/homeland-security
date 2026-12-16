package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.item.HandCuffs;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import net.kyori.adventure.text.Component;
import org.assertj.core.api.Assertions;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The registry answers on the thread of the click, so cuffing and uncuffing run there at once and
 * hand nothing to the scheduler.
 */
class HandCuffsImpTest {

    private static final String MAIN = "test-main-thread";

    /** What a click needs: the cuffs, the scheduler the test checks was never used, and the registry. */
    private record Setup(HandCuffsImp cuffs, BukkitScheduler scheduler, ToolRegistry registry) {
    }

    private static Setup setup() {
        Plugin plugin = Mockito.mock(Plugin.class);
        Server server = Mockito.mock(Server.class);
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(server.getScheduler()).thenReturn(scheduler);
        ToolRegistry registry = Mockito.mock(ToolRegistry.class);
        HandCuffsConfig config = Mockito.mock(HandCuffsConfig.class);
        Mockito.when(config.itemStack()).thenReturn(Mockito.mock(ItemStack.class));
        Mockito.when(config.keyedDescribable()).thenReturn(new SimpleKeyedDescribable(
                new NamespacedKey("tools", "handcuffs"), Describable.of(Component.text("Handcuffs"), Component.text("Cuffs"))));
        Mockito.when(config.nameMiniMessage()).thenReturn("Handcuffs");
        Mockito.when(config.descriptionMiniMessage()).thenReturn("Cuffs");
        Mockito.when(config.namespace()).thenReturn("tools");
        Mockito.when(config.key()).thenReturn("handcuffs");
        ToolHost host = Mockito.mock(ToolHost.class);
        Mockito.when(host.handCuffsConfig()).thenReturn(config);
        Mockito.when(host.plugin()).thenReturn(plugin);
        Mockito.when(host.toolRegistry()).thenReturn(registry);
        return new Setup(new HandCuffsImp(host), scheduler, registry);
    }

    private static Player officer(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.hasPermission("homelandsecurity.officer")).thenReturn(true);
        return player;
    }

    @Test
    @DisplayName("a click that finds the target cuffed uncuffs them at once, on the thread of the click")
    void uncuffsInsideTheClick() {
        Setup setup = setup();
        Player actor = officer(UUID.randomUUID());
        Player target = Mockito.mock(Player.class);
        UUID targetId = UUID.randomUUID();
        Mockito.when(target.getUniqueId()).thenReturn(targetId);
        Mockito.when(target.getName()).thenReturn("Bob");
        AtomicReference<String> touchedOn = new AtomicReference<>();
        Mockito.when(target.isOnline()).thenAnswer(_ -> {
            touchedOn.set(Thread.currentThread().getName());
            return false;
        });
        Mockito.when(setup.registry().isPlayerUnderEffect(targetId, HandCuffs.class)).thenReturn(true);
        PlayerInteractAtEntityEvent event = Mockito.mock(PlayerInteractAtEntityEvent.class);
        Mockito.when(event.getRightClicked()).thenReturn(target);

        Thread click = new Thread(() -> setup.cuffs().activate(actor, event), MAIN);
        click.start();
        Assertions.assertThatNoException().isThrownBy(click::join);

        Assertions.assertThat(touchedOn.get()).isEqualTo(MAIN);
        Mockito.verifyNoInteractions(setup.scheduler());
    }
}
