package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.ToolRegistry;
import net.democracycraft.homelandSecurity.api.gameplay.tool.ItemTool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.gameplay.tool.item.PepperSprayTool;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Objects;

/**
 * Listener that activates registered tools when their corresponding events fire.
 * <p>
 * Tools are activated from the registry instance, not from individual copies.
 * Each tool validates if it should respond to the event (e.g., by checking item in hand).
 */
public class ToolActivationListener implements Listener {

    private final HomelandSecurity plugin;
    private final ToolRegistry toolRegistry;

    public ToolActivationListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.toolRegistry = plugin.getToolRegistry();
    }

    /**
     * Handles PlayerInteractEvent for item tools like MagnifiedGlass.
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(@NotNull PlayerInteractEvent event) {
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
        Player actorPlayer = event.getPlayer();
        Entity clickedEntity = event.getRightClicked();

        // Only handle player-to-player interactions for now
        if (!(clickedEntity instanceof Player targetPlayer)) {
            return;
        }

        ItemStack itemInHand = actorPlayer.getInventory().getItemInMainHand();
        if (itemInHand.isEmpty()) {
            return;
        }

        activateMatchingToolsForEntity(actorPlayer, targetPlayer, event, itemInHand, PlayerInteractAtEntityEvent.class);
    }

    /**
     * Activates all tools that match the event type and whose namespace key is present in the item.
     *
     * @param <E>        the event type
     * @param player     the player who triggered the event
     * @param event      the event that was triggered
     * @param itemInHand the item the player is holding
     */
    @SuppressWarnings("unchecked")
    private <E extends Event> void activateMatchingTools(
            @NotNull Player player,
            @NotNull E event,
            @NotNull ItemStack itemInHand
    ) {
        Collection<? extends Tool<?>> tools = toolRegistry.getToolsByEventClass(PlayerInteractEvent.class);

        ItemMeta meta = itemInHand.getItemMeta();
        if (meta == null) {
            return;
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        for (Tool<?> tool : tools) {
            if (tool instanceof ItemTool<?>) {
                // Check if this item has the tool's namespace key
                if (pdc.has(tool.getNamespaceKey())) {
                    // Cast and activate
                    ((Tool<E>) tool).activate(player, event);
                }
            }
        }
    }

    /**
     * Activates all tools that match the event type for entity interactions.
     * The actor player (who triggered the tool) receives the event and activation.
     *
     * @param actorPlayer  the player who triggered the event
     * @param targetPlayer the player who was interacted with
     * @param event        the event that was triggered
     * @param itemInHand   the item the player is holding
     * @param eventClass   the class of the event
     * @param <E>          the event type
     */
    @SuppressWarnings("unchecked")
    private <E extends Event> void activateMatchingToolsForEntity(
            @NotNull Player actorPlayer,
            @NotNull Player targetPlayer,
            @NotNull E event,
            @NotNull ItemStack itemInHand,
            @NotNull Class<E> eventClass
    ) {
        Collection<? extends Tool<?>> tools = toolRegistry.getToolsByEventClass(eventClass);

        ItemMeta meta = itemInHand.getItemMeta();
        if (meta == null) {
            return;
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        for (Tool<?> tool : tools) {
            if (tool instanceof ItemTool<?>) {
                // Check if this item has the tool's namespace key
                if (pdc.has(tool.getNamespaceKey())) {
                    // For entity interactions, pass the target player
                    ((Tool<E>) tool).activate(actorPlayer, event);
                }
            }
        }
    }
}
