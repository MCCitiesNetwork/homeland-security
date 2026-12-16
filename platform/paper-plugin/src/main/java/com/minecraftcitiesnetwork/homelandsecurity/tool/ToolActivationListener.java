package com.minecraftcitiesnetwork.homelandsecurity.tool;

import java.util.function.LongSupplier;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ToolRegistry;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.ItemTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.AimIndependentTool;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import io.papermc.paper.persistence.PersistentDataContainerView;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Listener that activates registered tools when their corresponding events fire.
 * <p>
 * Tools are activated from the registry instance, not from individual copies.
 * Each tool validates if it should respond to the event (e.g., by checking item in hand).
 * <p>
 * Main thread only.
 */
public final class ToolActivationListener implements Listener {

    private final @NotNull Supplier<ToolRegistry> toolRegistry;

    private final @NotNull LongSupplier currentTick;

    /** The tick each player last used a tool in: one click fires several events, and only the first acts. */
    private final @NotNull Map<UUID, Long> cooldowns = new HashMap<>();
    private final @NotNull ToolRefusals refusals = new ToolRefusals();

    public ToolActivationListener(@NotNull Supplier<ToolRegistry> toolRegistry, @NotNull LongSupplier currentTick) {
        this.toolRegistry = toolRegistry;
        this.currentTick = currentTick;
    }

    private boolean isOnEventCooldown(@NotNull Player player) {
        long tick = currentTick.getAsLong();
        // No click yet reads as a click the tick before, which is no cooldown.
        long last = cooldowns.getOrDefault(player.getUniqueId(), tick - 1);
        cooldowns.put(player.getUniqueId(), tick);
        return last == tick;
    }

    /**
     * Whether this player is in handcuffs and holds a tool, which no tool answers to. They are told
     * once in a while; a held click fires this for every event.
     */
    private boolean refusedAsCuffed(@NotNull Player player, @NotNull ItemStack itemInHand) {
        if (!HandCuffsImp.isCuffedNow(player.getUniqueId()) || !holdsTool(itemInHand)) {
            return false;
        }
        refusals.tell(player, MessageKeys.TOOL_CUFFED_CANNOT_USE_LINE);
        return true;
    }

    private boolean holdsTool(@NotNull ItemStack itemInHand) {
        PersistentDataContainerView pdc = itemInHand.getPersistentDataContainer();
        return toolRegistry.get().allTools().stream().anyMatch(tool -> pdc.has(tool.namespaceKey()));
    }

    /** A player who left is forgotten by the listener and by every tool that keeps state per player. */
    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        cooldowns.remove(playerId);
        refusals.forget(playerId);
        toolRegistry.get().allTools().stream()
                .filter(PlayerForgetting.class::isInstance)
                .map(PlayerForgetting.class::cast)
                .forEach(forgetting -> forgetting.forget(playerId));
    }

    /**
     * Handles PlayerInteractEvent for item tools {@link ItemTool<Event>}
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(@NotNull PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack itemInHand = player.getInventory().getItemInMainHand();

        if (itemInHand.isEmpty()) {
            return;
        }

        if (refusedAsCuffed(player, itemInHand)) {
            return;
        }

        activateMatchingTools(player, event, itemInHand);
    }

    /**
     * Handles PlayerInteractAtEntityEvent for tools like HandCuffs.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteractAtEntity(@NotNull PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player actorPlayer = event.getPlayer();
        Entity clickedEntity = event.getRightClicked();

        ItemStack itemInHand = actorPlayer.getInventory().getItemInMainHand();
        if (itemInHand.isEmpty()) {
            return;
        }

        if (refusedAsCuffed(actorPlayer, itemInHand)) {
            return;
        }

        // The event cooldown is spent before any tool runs, whatever was clicked: a click on a mob or an
        // armor stand that is not consumed is followed by a use-item packet on the same tick, and that
        // second event must not find the tool's own cooldown just set and report it.
        if (isOnEventCooldown(actorPlayer)) {
            return;
        }

        // Aim-independent tools first: facing an entity suppresses PlayerInteractEvent, and those
        // tools (pepper spray) must fire whatever the player happens to be looking at.
        activateAimIndependentTools(actorPlayer, event, itemInHand);

        // Only handle player-to-player interactions, tools are only valid on players
        if (!(clickedEntity instanceof Player)) {
            return;
        }

        handleEventToolActivation(
                actorPlayer, event, itemInHand,
                toolRegistry.get().getToolsByEventClass(PlayerInteractAtEntityEvent.class));
    }

    /**
     * Handles a melee hit for the baton, which answers to the hit itself. A hit is not a held click, so
     * it takes no event cooldown. A cuffed player's hit is cancelled earlier unless
     * {@code cuffed-attacks-allowed} is on, and even then it uses no tool.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onEntityDamageByEntity(@NotNull EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }

        ItemStack itemInHand = player.getInventory().getItemInMainHand();
        if (itemInHand.isEmpty()) {
            return;
        }

        if (refusedAsCuffed(player, itemInHand)) {
            return;
        }

        handleEventToolActivation(
                player, event, itemInHand,
                toolRegistry.get().getToolsByEventClass(EntityDamageByEntityEvent.class));
    }

    /**
     * Fires the held item's aim-independent tools, which are registered against
     * {@code PlayerInteractEvent} but must also work when the click landed on an entity.
     */
    private void activateAimIndependentTools(
            @NotNull Player player,
            @NotNull Event event,
            @NotNull ItemStack itemInHand
    ) {
        PersistentDataContainerView pdc = itemInHand.getPersistentDataContainer();
        for (Tool<?> tool : toolRegistry.get().getToolsByEventClass(PlayerInteractEvent.class)) {
            if (tool instanceof AimIndependentTool aimIndependentTool && pdc.has(tool.namespaceKey())
                    && !refusals.refusedAsNonOfficer(player, tool, event)) {
                aimIndependentTool.activateAimIndependent(player);
            }
        }
    }

    private <E extends Event> void activateMatchingTools(
            @NotNull Player player,
            @NotNull E event,
            @NotNull ItemStack itemInHand
    ) {
        Collection<? extends Tool<?>> tools = toolRegistry.get().getToolsByEventClass(PlayerInteractEvent.class);

        if (isOnEventCooldown(player)) {
            return;
        }

        handleEventToolActivation(player, event, itemInHand, tools);
    }

    @SuppressWarnings("unchecked")
    private <EventType extends Event> void handleEventToolActivation(
            @NotNull Player player,
            @NotNull EventType event,
            @NotNull ItemStack itemInHand,
            @NotNull Collection<? extends Tool<?>> tools
    ) {
        PersistentDataContainerView pdc = itemInHand.getPersistentDataContainer();
        for (Tool<?> tool : tools) {
            if (tool instanceof ItemTool<?> && pdc.has(tool.namespaceKey())
                    && !refusals.refusedAsNonOfficer(player, tool, event)) {
                ((Tool<EventType>) tool).activate(player, event);
            }
        }
    }
}