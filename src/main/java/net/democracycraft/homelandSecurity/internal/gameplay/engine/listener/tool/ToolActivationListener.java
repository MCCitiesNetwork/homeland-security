package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.AimIndependentTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Listener that activates registered tools when their corresponding events fire.
 * <p>
 * Tools are activated from the registry instance, not from individual copies.
 * Each tool validates if it should respond to the event (e.g., by checking item in hand).
 */
public class ToolActivationListener implements Listener {

    private final HomelandSecurity plugin;
    private final ToolRegistry toolRegistry;

    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private static final long COOLDOWN_MILLIS = 50L;

    public ToolActivationListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.toolRegistry = plugin.getToolRegistry();
    }

    private boolean isOnEventCooldown(@NotNull Player player) {
        long currentTime = System.currentTimeMillis();
        long lastTime = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (currentTime - lastTime < COOLDOWN_MILLIS) {
            return true;
        }
        cooldowns.put(player.getUniqueId(), currentTime);
        return false;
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

        // Aim-independent tools first: facing an entity suppresses PlayerInteractEvent, and those
        // tools (pepper spray) must fire whatever the player happens to be looking at.
        activateAimIndependentTools(actorPlayer, itemInHand);

        // Only handle player-to-player interactions, tools are only valid on players
        if (!(clickedEntity instanceof Player targetPlayer)) {
            return;
        }

        activateMatchingToolsForEntity(actorPlayer, targetPlayer, event, itemInHand, PlayerInteractAtEntityEvent.class);
    }

    /**
     * Fires the held item's aim-independent tools, which are registered against
     * {@code PlayerInteractEvent} but must also work when the click landed on an entity.
     */
    private void activateAimIndependentTools(@NotNull Player player, @NotNull ItemStack itemInHand) {
        var pdc = itemInHand.getItemMeta() == null ? null : itemInHand.getItemMeta().getPersistentDataContainer();
        if (pdc == null) {
            return;
        }

        for (Tool<?> tool : toolRegistry.getToolsByEventClass(PlayerInteractEvent.class)) {
            if (tool instanceof AimIndependentTool aimIndependentTool && pdc.has(tool.getNamespaceKey())) {
                aimIndependentTool.activateAimIndependent(player);
            }
        }
    }

    private <E extends Event> void activateMatchingTools(
            @NotNull Player player,
            @NotNull E event,
            @NotNull ItemStack itemInHand
    ) {
        Collection<? extends Tool<?>> tools = toolRegistry.getToolsByEventClass(PlayerInteractEvent.class);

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
        ItemMeta meta = itemInHand.getItemMeta();
        if (meta == null) {
            return;
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        for (Tool<?> tool : tools) {
            if (tool instanceof ItemTool<?>) {
                if (pdc.has(tool.getNamespaceKey())) {
                    ((Tool<EventType>) tool).activate(player, event);
                }
            }
        }
    }

    private <E extends Event> void activateMatchingToolsForEntity(
            @NotNull Player actorPlayer,
            @NotNull Player targetPlayer,
            @NotNull E event,
            @NotNull ItemStack itemInHand,
            @NotNull Class<E> eventClass
    ) {
        Collection<? extends Tool<?>> tools = toolRegistry.getToolsByEventClass(eventClass);

        if (isOnEventCooldown(actorPlayer)) {
            return;
        }

        handleEventToolActivation(actorPlayer, event, itemInHand, tools);
    }
}