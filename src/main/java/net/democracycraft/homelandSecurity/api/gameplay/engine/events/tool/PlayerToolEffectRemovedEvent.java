package net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Event fired when a tool effect is removed from a player.
 * This can happen due to expiration, manual removal, or other causes.
 */
public class PlayerToolEffectRemovedEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    /**
     * Reason why the effect was removed.
     */
    public enum RemovalReason {
        /** Effect expired naturally */
        EXPIRED,
        /** Effect was manually removed by another player */
        MANUAL_REMOVAL,
        /** Player disconnected */
        PLAYER_DISCONNECT,
        /** Plugin reload or shutdown */
        PLUGIN_UNLOAD,
        /** The affected player broke out of the effect themselves (handcuff escape roll) */
        ESCAPED,
        /** Unknown or other reason */
        OTHER
    }

    private final Player affectedPlayer;
    private final PlayerEffectTool<?> effectTool;
    private final RemovalReason reason;
    private final Player removerPlayer;

    /**
     * Creates a new PlayerToolEffectRemovedEvent.
     *
     * @param affectedPlayer the player whose effect was removed
     * @param effectTool     the effect tool that was removed
     * @param reason         the reason for removal
     * @param removerPlayer  the player who removed the effect (nullable if not applicable)
     */
    public PlayerToolEffectRemovedEvent(
            @NotNull Player affectedPlayer,
            @NotNull PlayerEffectTool<?> effectTool,
            @NotNull RemovalReason reason,
            @Nullable Player removerPlayer
    ) {
        super(affectedPlayer);
        this.affectedPlayer = affectedPlayer;
        this.effectTool = effectTool;
        this.reason = reason;
        this.removerPlayer = removerPlayer;
    }

    /**
     * Gets the player whose effect was removed.
     *
     * @return the affected player
     */
    public @NotNull Player getAffectedPlayer() {
        return affectedPlayer;
    }

    /**
     * Gets the effect tool that was removed.
     *
     * @return the effect tool
     */
    public @NotNull PlayerEffectTool<?> getEffectTool() {
        return effectTool;
    }

    /**
     * Gets the reason why the effect was removed.
     *
     * @return the removal reason
     */
    public @NotNull RemovalReason getReason() {
        return reason;
    }

    /**
     * Gets the player who removed the effect, if applicable.
     *
     * @return the remover player, or null if not applicable
     */
    public @Nullable Player getRemoverPlayer() {
        return removerPlayer;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

