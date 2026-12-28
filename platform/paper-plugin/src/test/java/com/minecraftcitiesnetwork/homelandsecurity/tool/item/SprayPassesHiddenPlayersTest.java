package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import net.kyori.adventure.text.Component;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The taser and the pepper spray go through a player their user cannot see, and still hit everyone else. */
class SprayPassesHiddenPlayersTest {

    private final PresenceServer here = new PresenceServer();
    private final Player user = here.join("Officer");
    private final Player hidden = here.join("Morgan");
    private final Player open = here.join("Riley");
    private final World world = Mockito.mock(World.class);
    private final ToolHost host = Mockito.mock(ToolHost.class);

    /** Which entities the tool lets its shot land on. */
    @SuppressWarnings("unchecked")
    private Predicate<Entity> targetsOf(Consumer<Player> use) {
        Location eyes = new Location(world, 0, 64, 0);
        Mockito.when(user.getEyeLocation()).thenReturn(eyes);
        Mockito.when(user.getLocation()).thenReturn(eyes);
        Mockito.when(user.getWorld()).thenReturn(world);
        use.accept(user);
        ArgumentCaptor<Predicate<Entity>> filter = ArgumentCaptor.forClass(Predicate.class);
        Mockito.verify(world).rayTraceEntities(Mockito.any(Location.class), Mockito.any(), Mockito.anyDouble(),
                Mockito.anyDouble(), filter.capture());
        return filter.getValue();
    }

    private void hostTools() {
        ToolRegistry registry = Mockito.mock(ToolRegistry.class);
        Mockito.when(registry.getRemainingCooldownTime(Mockito.any(), Mockito.any())).thenReturn(OptionalLong.empty());
        Mockito.when(host.plugin()).thenReturn(here.plugin);
        Mockito.when(host.toolRegistry()).thenReturn(registry);
        here.filter.hide(hidden.getUniqueId());
    }

    private static SimpleKeyedDescribable named(String key) {
        return new SimpleKeyedDescribable(new NamespacedKey("tools", key), Describable.of(Component.text(key), Component.text(key)));
    }

    private void assertPassesOnlyTheHidden(Predicate<Entity> targets) {
        Assertions.assertThat(targets.test(open)).isTrue();
        Assertions.assertThat(targets.test(user)).isFalse();
        Assertions.assertThat(targets.test(hidden)).isFalse();
        here.filter.letSee(user.getUniqueId());
        Assertions.assertThat(targets.test(hidden)).isTrue();
    }

    @Test
    @DisplayName("the taser")
    void taser() {
        hostTools();
        TaserToolConfig config = Mockito.mock(TaserToolConfig.class);
        Mockito.when(config.itemStack()).thenReturn(Mockito.mock(ItemStack.class));
        Mockito.when(config.keyedDescribable()).thenReturn(named("taser"));
        Mockito.when(config.nameMiniMessage()).thenReturn("Taser");
        Mockito.when(config.descriptionMiniMessage()).thenReturn("Taser");
        Mockito.when(config.namespace()).thenReturn("tools");
        Mockito.when(config.key()).thenReturn("taser");
        Mockito.when(host.taserToolConfig()).thenReturn(config);

        assertPassesOnlyTheHidden(targetsOf(new TaserToolImp(host)::activateAimIndependent));
    }

    @Test
    @DisplayName("the pepper spray")
    void pepperSpray() {
        hostTools();
        PepperSprayToolConfig config = Mockito.mock(PepperSprayToolConfig.class);
        Mockito.when(config.itemStack()).thenReturn(Mockito.mock(ItemStack.class));
        Mockito.when(config.keyedDescribable()).thenReturn(named("pepperspray"));
        Mockito.when(config.nameMiniMessage()).thenReturn("Spray");
        Mockito.when(config.descriptionMiniMessage()).thenReturn("Spray");
        Mockito.when(config.namespace()).thenReturn("tools");
        Mockito.when(config.key()).thenReturn("pepperspray");
        Mockito.when(config.particle()).thenReturn(Optional.empty());
        Mockito.when(host.pepperSprayToolConfig()).thenReturn(config);

        assertPassesOnlyTheHidden(targetsOf(new PepperSprayToolImp(host)::activateAimIndependent));
    }
}
