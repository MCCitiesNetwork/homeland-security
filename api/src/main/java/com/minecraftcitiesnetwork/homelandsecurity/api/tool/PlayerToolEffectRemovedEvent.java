package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityPlayerEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Event fired when a tool effect is removed from a player.
 * This can happen due to expiration, manual removal, or other causes.
 */
public class PlayerToolEffectRemovedEvent extends HomelandSecurityPlayerEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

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

    private final @NotNull Player affectedPlayer;
    private final @NotNull PlayerEffectTool<?> effectTool;
    private final @NotNull RemovalReason reason;
    private final @Nullable Player removerPlayer;

    /**
     * Creates a new PlayerToolEffectRemovedEvent.
     *
     * @param affectedPlayer the player whose effect was removed
     * @param effectTool     the effect tool that was removed
     * @param reason         the reason for removal
     * @param removerPlayer  the player who removed the effect
     */
    public PlayerToolEffectRemovedEvent(
            @NotNull Player affectedPlayer,
            @NotNull PlayerEffectTool<?> effectTool,
            @NotNull RemovalReason reason,
            @NotNull Player removerPlayer
    ) {
        super(affectedPlayer);
        this.affectedPlayer = affectedPlayer;
        this.effectTool = effectTool;
        this.reason = reason;
        this.removerPlayer = removerPlayer;
    }

    /**
     * Creates the event for an effect that no player removed, such as one that expired.
     *
     * @param affectedPlayer the player whose effect was removed
     * @param effectTool     the effect tool that was removed
     * @param reason         the reason for removal
     */
    public PlayerToolEffectRemovedEvent(
            @NotNull Player affectedPlayer,
            @NotNull PlayerEffectTool<?> effectTool,
            @NotNull RemovalReason reason
    ) {
        super(affectedPlayer);
        this.affectedPlayer = affectedPlayer;
        this.effectTool = effectTool;
        this.reason = reason;
        this.removerPlayer = null;
    }

    /**
     * Gets the player whose effect was removed.
     *
     * @return the affected player
     */
    public @NotNull Player affectedPlayer() {
        return affectedPlayer;
    }

    /**
     * Gets the effect tool that was removed.
     *
     * @return the effect tool
     */
    public @NotNull PlayerEffectTool<?> effectTool() {
        return effectTool;
    }

    /**
     * Gets the reason why the effect was removed.
     *
     * @return the removal reason
     */
    public @NotNull RemovalReason reason() {
        return reason;
    }

    /**
     * Gets the player who removed the effect, if applicable.
     *
     * @return the remover player, or empty if no player removed it
     */
    public @NotNull Optional<Player> removerPlayer() {
        return Optional.ofNullable(removerPlayer);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

