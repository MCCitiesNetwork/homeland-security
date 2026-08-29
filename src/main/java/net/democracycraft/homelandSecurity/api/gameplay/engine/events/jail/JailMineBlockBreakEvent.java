package net.democracycraft.homelandSecurity.api.gameplay.engine.events.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player breaks a block inside a jail mine region.
 * <p>
 * Fired for every break inside a {@code JAIL_MINE} region regardless of whether the breaker is
 * serving a sentence — consumers decide what the break means (the plugin's own listener awards
 * sentence reductions only to jailed players). Cancelling this event cancels the underlying
 * {@link org.bukkit.event.block.BlockBreakEvent} as well: the block stays, no credit is awarded.
 */
public class JailMineBlockBreakEvent extends HomelandSecurityPlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Region mineRegion;
    private final Block block;
    private boolean cancelled;

    /**
     * Creates a new JailMineBlockBreakEvent.
     *
     * @param player     the player who broke the block
     * @param mineRegion the jail mine region the block belongs to
     * @param block      the broken block
     */
    public JailMineBlockBreakEvent(@NotNull Player player, @NotNull Region mineRegion, @NotNull Block block) {
        super(player);
        this.mineRegion = mineRegion;
        this.block = block;
    }

    /**
     * Gets the jail mine region the block was broken in.
     *
     * @return the mine region
     */
    public @NotNull Region getMineRegion() {
        return mineRegion;
    }

    /**
     * Gets the broken block.
     *
     * @return the block
     */
    public @NotNull Block getBlock() {
        return block;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
