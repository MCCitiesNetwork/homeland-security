package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.BatonToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsConfig;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.PepperSprayToolImp;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.TaserToolImp;
import io.papermc.paper.persistence.PersistentDataContainerView;
import net.kyori.adventure.text.Component;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.UUID;

/** The officer node is asked once, by the listener, for every police tool. */
class ToolActivationListenerTest {

    private static final NamespacedKey KEY = new NamespacedKey("tools", "held");

    /** The tick every click in a test lands on. */
    private static final long TICK = 1_000L;

    private static Player holder(boolean officer) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(player.hasPermission("homelandsecurity.officer")).thenReturn(officer);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        ItemStack held = Mockito.mock(ItemStack.class);
        PersistentDataContainerView container = Mockito.mock(PersistentDataContainerView.class);
        Mockito.when(container.has(KEY)).thenReturn(true);
        Mockito.when(held.getPersistentDataContainer()).thenReturn(container);
        Mockito.when(held.isEmpty()).thenReturn(false);
        Mockito.when(inventory.getItemInMainHand()).thenReturn(held);
        Mockito.when(player.getInventory()).thenReturn(inventory);
        return player;
    }

    private static ToolRegistry registryHolding(Class<?> eventClass, Tool<?> tool) {
        ToolRegistry registry = Mockito.mock(ToolRegistry.class);
        Mockito.when(registry.getToolsByEventClass(eventClass)).thenAnswer(_ -> List.of(tool));
        return registry;
    }

    private static PlayerInteractEvent click(Player player) {
        return click(player, Action.RIGHT_CLICK_AIR);
    }

    private static PlayerInteractEvent click(Player player, Action action) {
        PlayerInteractEvent event = Mockito.mock(PlayerInteractEvent.class);
        Mockito.when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getAction()).thenReturn(action);
        return event;
    }

    private static PlayerInteractAtEntityEvent clickOn(Player player, Entity clicked) {
        PlayerInteractAtEntityEvent event = Mockito.mock(PlayerInteractAtEntityEvent.class);
        Mockito.when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getRightClicked()).thenReturn(clicked);
        return event;
    }

    /** A hit by {@code player} that harms another player: a use of the baton. */
    private static EntityDamageByEntityEvent hitBy(Player player) {
        return hitOn(player, Mockito.mock(Player.class));
    }

    private static EntityDamageByEntityEvent hitOn(Player player, Entity hit) {
        EntityDamageByEntityEvent event = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(event.getDamager()).thenReturn(player);
        Mockito.when(event.getEntity()).thenReturn(hit);
        Mockito.when(event.getFinalDamage()).thenReturn(2.0D);
        return event;
    }

    /** A mock of {@code type} held under {@link #KEY}, which answers the events the real tool answers. */
    private static <T extends OfficerTool & Tool<?>> T tool(Class<T> type, String noPermissionKey) {
        T tool = Mockito.mock(type);
        Mockito.when(tool.namespaceKey()).thenReturn(KEY);
        Mockito.when(tool.noPermissionKey()).thenReturn(noPermissionKey);
        Mockito.when(tool.answersTo(Mockito.any())).thenCallRealMethod();
        return tool;
    }

    private static BatonToolImp baton() {
        return tool(BatonToolImp.class, MessageKeys.TOOL_BATON_NO_PERMISSION);
    }

    private static TaserToolImp taser() {
        return tool(TaserToolImp.class, MessageKeys.TOOL_TASER_NO_PERMISSION);
    }

    private static PepperSprayToolImp spray() {
        return tool(PepperSprayToolImp.class, MessageKeys.TOOL_PEPPER_SPRAY_NO_PERMISSION_LINE);
    }

    private static HandCuffsImp cuffs() {
        return tool(HandCuffsImp.class, MessageKeys.TOOL_CUFFS_NO_PERMISSION_LINE);
    }

    @Test
    @DisplayName("a non-officer is refused the baton with its own line, and it never activates")
    void batonRefused() {
        BatonToolImp baton = baton();
        ToolActivationListener listener = new ToolActivationListener(
                () -> registryHolding(EntityDamageByEntityEvent.class, baton), () -> TICK);

        listener.onEntityDamageByEntity(hitBy(holder(false)));

        Mockito.verify(baton).noPermissionKey();
        Mockito.verify(baton, Mockito.never()).activate(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("an officer's hit activates the baton")
    void officerActivatesTheBaton() {
        BatonToolImp baton = baton();
        ToolActivationListener listener = new ToolActivationListener(
                () -> registryHolding(EntityDamageByEntityEvent.class, baton), () -> TICK);
        EntityDamageByEntityEvent event = hitBy(holder(true));

        listener.onEntityDamageByEntity(event);

        Mockito.verify(baton).activate(Mockito.any(), Mockito.eq(event));
    }

    @Test
    @DisplayName("a non-officer refused the baton and then the taser at once is told only once")
    void batonAndTaserShareOneRefusalWindow() {
        TaserToolImp taser = taser();
        BatonToolImp baton = baton();
        ToolRegistry registry = Mockito.mock(ToolRegistry.class);
        Mockito.when(registry.getToolsByEventClass(EntityDamageByEntityEvent.class)).thenAnswer(_ -> List.of(baton));
        Mockito.when(registry.getToolsByEventClass(PlayerInteractEvent.class)).thenAnswer(_ -> List.of(taser));
        ToolActivationListener listener = new ToolActivationListener(() -> registry, () -> TICK);
        Player player = holder(false);

        listener.onEntityDamageByEntity(hitBy(player));
        listener.onPlayerInteract(click(player));

        Mockito.verify(player, Mockito.times(1)).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("a non-officer is refused the taser with its own line, and it never fires")
    void taserRefused() {
        TaserToolImp taser = taser();
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, taser), () -> TICK);

        listener.onPlayerInteract(click(holder(false)));

        Mockito.verify(taser).noPermissionKey();
        Mockito.verify(taser, Mockito.never()).activate(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a non-officer is refused the pepper spray on a click on a mob, and it never sprays")
    void sprayRefused() {
        PepperSprayToolImp spray = spray();
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, spray), () -> TICK);

        listener.onPlayerInteractAtEntity(clickOn(holder(false), Mockito.mock(Entity.class)));

        Mockito.verify(spray).noPermissionKey();
        Mockito.verify(spray, Mockito.never()).activateAimIndependent(Mockito.any());
    }

    @Test
    @DisplayName("a non-officer is refused the handcuffs, and nobody is cuffed")
    void cuffsRefused() {
        HandCuffsImp cuffs = cuffs();
        ToolActivationListener listener = new ToolActivationListener(
                () -> registryHolding(PlayerInteractAtEntityEvent.class, cuffs), () -> TICK);

        listener.onPlayerInteractAtEntity(clickOn(holder(false), Mockito.mock(Player.class)));

        Mockito.verify(cuffs).noPermissionKey();
        Mockito.verify(cuffs, Mockito.never()).activate(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("an officer is not refused, and the tool activates")
    void officerActivates() {
        TaserToolImp taser = taser();
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, taser), () -> TICK);
        PlayerInteractEvent event = click(holder(true));

        listener.onPlayerInteract(event);

        Mockito.verify(taser).activate(Mockito.any(), Mockito.eq(event));
    }

    @Test
    @DisplayName("the officer holding the prisoner uncuffs without the node, since the tool lets them")
    void holderMayUncuffWithoutTheNode() {
        HandCuffsImp cuffs = cuffs();
        Mockito.when(cuffs.mayUseWithoutNode(Mockito.any(), Mockito.any())).thenReturn(true);
        ToolActivationListener listener = new ToolActivationListener(
                () -> registryHolding(PlayerInteractAtEntityEvent.class, cuffs), () -> TICK);
        Player prisoner = Mockito.mock(Player.class);
        PlayerInteractAtEntityEvent event = clickOn(holder(false), prisoner);

        listener.onPlayerInteractAtEntity(event);

        Mockito.verify(cuffs).activate(Mockito.any(), Mockito.eq(event));
    }

    @Test
    @DisplayName("the cuffs let nobody without the node act on a player they do not hold")
    void strangerMayNotUseTheCuffsWithoutTheNode() {
        HandCuffsImp cuffs = Mockito.mock(HandCuffsImp.class, Mockito.CALLS_REAL_METHODS);
        Player prisoner = Mockito.mock(Player.class);
        Mockito.when(prisoner.getUniqueId()).thenReturn(UUID.randomUUID());
        PlayerInteractAtEntityEvent event = clickOn(holder(false), prisoner);

        Assertions.assertThat(cuffs.mayUseWithoutNode(event.getPlayer(), event)).isFalse();
    }

    @Test
    @DisplayName("a second click on a mob in the same tick does not spray again, since the event cooldown is spent first")
    void eventCooldownIsSpentBeforeTheToolRuns() {
        PepperSprayToolImp spray = spray();
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, spray), () -> TICK);
        Player officer = holder(true);
        Entity mob = Mockito.mock(Entity.class);

        listener.onPlayerInteractAtEntity(clickOn(officer, mob));
        listener.onPlayerInteractAtEntity(clickOn(officer, mob));

        Mockito.verify(spray, Mockito.times(1)).activateAimIndependent(officer);
    }

    @Test
    @DisplayName("a click on the next tick acts again: the event cooldown lasts one tick")
    void theEventCooldownLastsOneTick() {
        PepperSprayToolImp spray = spray();
        AtomicLong tick = new AtomicLong(TICK);
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, spray), tick::get);
        Player officer = holder(true);
        Entity mob = Mockito.mock(Entity.class);

        listener.onPlayerInteractAtEntity(clickOn(officer, mob));
        tick.incrementAndGet();
        listener.onPlayerInteractAtEntity(clickOn(officer, mob));

        Mockito.verify(spray, Mockito.times(2)).activateAimIndependent(officer);
    }

    @Test
    @DisplayName("a cuffed player holding a tool is refused every tool, and is told so")
    void cuffedPlayerUsesNoTool() {
        TaserToolImp taser = taser();
        ToolRegistry registry = registryHolding(PlayerInteractEvent.class, taser);
        Mockito.when(registry.allTools()).thenAnswer(_ -> List.of(taser));
        ToolActivationListener listener = new ToolActivationListener(() -> registry, () -> TICK);
        Player cuffed = holder(true);
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(Mockito.mock(BukkitScheduler.class, Mockito.RETURNS_MOCKS));
            bukkit.when(Bukkit::getPluginManager).thenReturn(Mockito.mock(PluginManager.class));
            Cuffing cuffing = cuff(cuffed);
            try {
                PlayerInteractEvent event = click(cuffed);

                listener.onPlayerInteract(event);

                Mockito.verify(taser, Mockito.never()).activate(Mockito.any(), Mockito.any());
                Mockito.verify(cuffed).sendMessage(Mockito.any(Component.class));
                Assertions.assertThat(cuffing.cuffs().mayUseWithoutNode(cuffing.officer(), clickOn(cuffing.officer(), cuffed)))
                        .as("the officer holding them may uncuff them without the node").isTrue();
            } finally {
                HandCuffsImp.releaseLeash(cuffed.getUniqueId());
            }
        }
    }

    /** The handcuffs a player was cuffed with, and the officer who holds them. */
    private record Cuffing(HandCuffsImp cuffs, Player officer) {
    }

    /** Cuffs {@code target} through the production path: a click of an officer on them. */
    private static Cuffing cuff(Player target) {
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
        Mockito.when(host.plugin()).thenReturn(Mockito.mock(Plugin.class));
        Mockito.when(host.toolRegistry()).thenReturn(Mockito.mock(ToolRegistry.class));
        Player officer = holder(true);
        Mockito.when(target.getName()).thenReturn("Bob");
        PlayerInteractAtEntityEvent event = clickOn(officer, target);

        HandCuffsImp cuffs = new HandCuffsImp(host);
        cuffs.activate(officer, event);

        Assertions.assertThat(HandCuffsImp.isCuffedNow(target.getUniqueId())).as("cuffed").isTrue();
        return new Cuffing(cuffs, officer);
    }

    @Test
    @DisplayName("a cuffed officer's baton hit uses no tool, even where cuffed players may fight")
    void cuffedPlayerUsesNoBaton() {
        BatonToolImp baton = baton();
        ToolRegistry registry = registryHolding(EntityDamageByEntityEvent.class, baton);
        Mockito.when(registry.allTools()).thenAnswer(_ -> List.of(baton));
        ToolActivationListener listener = new ToolActivationListener(() -> registry, () -> TICK);
        Player cuffed = holder(true);
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(Mockito.mock(BukkitScheduler.class, Mockito.RETURNS_MOCKS));
            bukkit.when(Bukkit::getPluginManager).thenReturn(Mockito.mock(PluginManager.class));
            cuff(cuffed);
            try {
                listener.onEntityDamageByEntity(hitBy(cuffed));

                Mockito.verify(baton, Mockito.never()).activate(Mockito.any(), Mockito.any());
                Mockito.verify(cuffed).sendMessage(Mockito.any(Component.class));
            } finally {
                HandCuffsImp.releaseLeash(cuffed.getUniqueId());
            }
        }
    }

    @Test
    @DisplayName("a non-officer who mines with a taser in hand is told nothing, and it never fires")
    void miningWithATaserTellsNothing() {
        TaserToolImp taser = taser();
        ToolActivationListener listener = new ToolActivationListener(() -> registryHolding(PlayerInteractEvent.class, taser), () -> TICK);
        Player player = holder(false);

        listener.onPlayerInteract(click(player, Action.LEFT_CLICK_BLOCK));

        Mockito.verify(player, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Mockito.verify(taser, Mockito.never()).activate(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a non-officer who hits a zombie with a baton in hand is told nothing, and it never activates")
    void hittingAMobWithABatonTellsNothing() {
        BatonToolImp baton = baton();
        ToolActivationListener listener = new ToolActivationListener(
                () -> registryHolding(EntityDamageByEntityEvent.class, baton), () -> TICK);
        Player player = holder(false);

        listener.onEntityDamageByEntity(hitOn(player, Mockito.mock(Zombie.class)));

        Mockito.verify(player, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Mockito.verify(baton, Mockito.never()).activate(Mockito.any(), Mockito.any());
    }
}
