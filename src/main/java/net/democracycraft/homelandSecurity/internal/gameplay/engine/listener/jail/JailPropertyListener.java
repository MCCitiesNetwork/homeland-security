package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailProperty;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.ServingRegions;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.JailHistoryDao;
import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Keeps what a prison produces inside the prison.
 * <p>
 * Confiscation empties a prisoner at the gate and the release restores them exactly, so a sentence
 * cannot be carried out on their own body. This closes the two ways around that: handing it to
 * somebody on the outside, and posting it ahead into a chest.
 * <p>
 * Both are the same rule read twice. Anything a prisoner produces or drops inside is marked with
 * the jailing it came from ({@link JailProperty}); a marked stack may then only be picked up by the
 * prisoner serving that jailing, and may only come to rest in their own pockets or in a container
 * that is itself inside the prison. Marked ore thrown over the wall is worthless to whoever finds
 * it, and a chest on the outside — or an ender chest anywhere, which is a chest on the outside by
 * another name — will not take it.
 */
public class JailPropertyListener implements Listener {

    /** How often a blocked player is told why, so a hopeless pickup cannot become a spam machine. */
    private static final long NOTICE_INTERVAL_MS = 5_000L;

    private final @NotNull HomelandSecurity plugin;

    /** Last time each player was told, keyed by player. Only ever touched on the main thread. */
    private final @NotNull Map<UUID, Long> lastNoticeAt = new HashMap<>();

    public JailPropertyListener(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Marks what the jail mine pays out.
     * <p>
     * At {@code MONITOR}, after the mine has decided whether the block drops at all: when
     * {@code drop-items} is off there is nothing here to mark, and when it is on every stack is
     * marked before it can be touched.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockDropItem(@NotNull BlockDropItemEvent event) {
        UUID jailing = markingJailingOf(event.getPlayer());
        if (jailing == null || !ServingRegions.contains(plugin, event.getBlock().getLocation())) {
            return;
        }

        for (Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            JailProperty.stamp(plugin, stack, jailing);
            drop.setItemStack(stack);
        }
    }

    /**
     * Marks anything a prisoner throws down inside. Catches what the mine did not: a stack handed
     * to them, or one that predates the rule being switched on.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPlayerDropItem(@NotNull PlayerDropItemEvent event) {
        UUID jailing = markingJailingOf(event.getPlayer());
        if (jailing == null || !ServingRegions.contains(plugin, event.getItemDrop().getLocation())) {
            return;
        }

        ItemStack stack = event.getItemDrop().getItemStack();
        JailProperty.stamp(plugin, stack, jailing);
        event.getItemDrop().setItemStack(stack);
    }

    /**
     * Refuses a marked item to anybody but the prisoner it belongs to.
     * <p>
     * That includes the prisoner themselves once their sentence is over: nothing dropped inside
     * survives the gate, so a stack left lying in a cell is worthless to everyone rather than a
     * parcel waiting for whoever the owner tells about it.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityPickupItem(@NotNull EntityPickupItemEvent event) {
        if (!isEnabled()) {
            return;
        }

        UUID owningJailing = JailProperty.stampOf(plugin, event.getItem().getItemStack());
        if (owningJailing == null) {
            return;
        }

        Player picker = event.getEntity() instanceof Player player ? player : null;
        if (picker != null && owningJailing.equals(servingJailingOf(picker))) {
            return;
        }

        event.setCancelled(true);
        if (picker != null) {
            notice(picker, false);
        }
    }

    /**
     * Stops a hopper from carrying a marked item off the floor and out of the prison.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInventoryPickupItem(@NotNull InventoryPickupItemEvent event) {
        if (!isEnabled() || !JailProperty.isStamped(plugin, event.getItem().getItemStack())) {
            return;
        }

        if (!allowsJailProperty(event.getInventory())) {
            event.setCancelled(true);
        }
    }

    /**
     * Refuses to let a marked stack be put anywhere it could be collected from the outside.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!isEnabled()) {
            return;
        }

        // A shift-click sends the stack to the inventory it was not clicked in; everything else
        // leaves it where the click landed.
        Inventory destination = event.isShiftClick()
                ? otherInventory(event)
                : event.getClickedInventory();

        // The item check is cheap and almost always false; the destination check is a region lookup.
        if (!involvesJailProperty(event) || allowsJailProperty(destination)) {
            return;
        }

        event.setCancelled(true);
        if (event.getWhoClicked() instanceof Player player) {
            notice(player, true);
        }
    }

    /**
     * The same refusal for a drag, which spreads one stack over several slots at once.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(@NotNull InventoryDragEvent event) {
        if (!isEnabled() || !JailProperty.isStamped(plugin, event.getOldCursor())) {
            return;
        }

        Inventory top = event.getView().getTopInventory();
        if (allowsJailProperty(top)) {
            return;
        }

        // Raw slots below the top inventory's size are the top inventory's own.
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < top.getSize()) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) {
                    notice(player, true);
                }
                return;
            }
        }
    }

    /**
     * Stops a hopper or dropper chain from walking a marked stack out of the prison one container
     * at a time.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInventoryMoveItem(@NotNull InventoryMoveItemEvent event) {
        if (!isEnabled() || !JailProperty.isStamped(plugin, event.getItem())) {
            return;
        }

        if (!allowsJailProperty(event.getDestination())) {
            event.setCancelled(true);
        }
    }

    /**
     * Whether a marked stack is allowed to come to rest here.
     * <p>
     * A player's own pockets are fine — that is where it already is — and so is any container
     * standing inside the prison. Everything else is refused, including an inventory with no place
     * in the world at all: an ender chest is reachable from anywhere, which is exactly what this
     * rule exists to prevent.
     *
     * @param inventory the inventory the stack would land in, or null when it lands nowhere
     */
    private boolean allowsJailProperty(@Nullable Inventory inventory) {
        if (inventory == null) {
            return true;
        }

        InventoryType type = inventory.getType();
        if (type == InventoryType.PLAYER || type == InventoryType.CRAFTING) {
            return true;
        }

        Location location = inventory.getLocation();
        return location != null && ServingRegions.contains(plugin, location);
    }

    /**
     * Whether this click moves a marked stack: the one under the pointer, the one on the cursor, or
     * the one a number key would swap in.
     */
    private boolean involvesJailProperty(@NotNull InventoryClickEvent event) {
        if (JailProperty.isStamped(plugin, event.getCurrentItem())
                || JailProperty.isStamped(plugin, event.getCursor())) {
            return true;
        }

        int hotbarButton = event.getHotbarButton();
        return hotbarButton >= 0
                && JailProperty.isStamped(plugin, event.getWhoClicked().getInventory().getItem(hotbarButton));
    }

    private static @Nullable Inventory otherInventory(@NotNull InventoryClickEvent event) {
        Inventory clicked = event.getClickedInventory();
        if (clicked == null) {
            return null;
        }
        return clicked.equals(event.getView().getTopInventory())
                ? event.getView().getBottomInventory()
                : event.getView().getTopInventory();
    }

    /**
     * The jailing whose mark should go on what this player produces, or null when they are not
     * serving one or the rule is switched off.
     */
    private @Nullable UUID markingJailingOf(@Nullable Player player) {
        return isEnabled() ? servingJailingOf(player) : null;
    }

    /**
     * The jailing a player is currently serving, or null when they are not serving one.
     */
    private @Nullable UUID servingJailingOf(@Nullable Player player) {
        if (player == null) {
            return null;
        }

        JailingManager jailingManager;
        try {
            jailingManager = plugin.getJailingManager();
        } catch (IllegalStateException notReadyYet) {
            return null;
        }

        if (jailingManager.getRemainingSentenceMs(player.getUniqueId()).orElse(0L) <= 0L) {
            return null;
        }

        return jailingManager.getActiveSentence(player.getUniqueId())
                .map(JailHistoryDao::getChangeUuid)
                .orElse(null);
    }

    /**
     * Tells a blocked player why, at most once every few seconds.
     * <p>
     * A refused pickup fires every tick the player stands on the item, and a refused click is the
     * kind of thing somebody tries three times before believing it - so the reason has to be rate
     * limited or it becomes the noise it was meant to prevent.
     *
     * @param player    the player who was refused
     * @param depositing true for a container they tried to put it in, false for a pickup
     */
    private void notice(@NotNull Player player, boolean depositing) {
        long now = System.currentTimeMillis();
        Long lastAt = lastNoticeAt.get(player.getUniqueId());
        if (lastAt != null && now - lastAt < NOTICE_INTERVAL_MS) {
            return;
        }
        lastNoticeAt.put(player.getUniqueId(), now);

        if (depositing) {
            plugin.getJailNotificationService().notifyJailPropertyDepositBlocked(player);
        } else {
            plugin.getJailNotificationService().notifyJailPropertyPickupBlocked(player);
        }
    }

    /**
     * Whether prison property stays in the prison. A config that has not loaded yet reads as off,
     * so nothing is marked that the enforcement side could not then be trusted to police.
     */
    private boolean isEnabled() {
        JailingConfig config;
        try {
            config = plugin.getJailingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
        return config.jailPropertyStaysInJail();
    }
}
