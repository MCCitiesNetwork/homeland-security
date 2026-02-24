package net.democracycraft.homelandSecurity.api.gameplay.engine.events.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.tool.PlayerEffectTool;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a player is affected by a PlayerEffectTool.
 * This covers all effect-based tools like handcuffs, tasers, etc.
 */
public class PlayerToolAffectedEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player affectedPlayer;
    private final PlayerEffectTool<?> effectTool;
    private final long durationMillis;

    /**
     * Creates a new PlayerToolAffectedEvent.
     *
     * @param actorPlayer    the player who used the tool
     * @param affectedPlayer the player who is affected by the tool
     * @param effectTool     the effect tool that was used
     * @param durationMillis the duration of the effect in milliseconds
     */
    public PlayerToolAffectedEvent(
            @NotNull Player actorPlayer,
            @NotNull Player affectedPlayer,
            @NotNull PlayerEffectTool<?> effectTool,
            long durationMillis
    ) {
        super(actorPlayer);
        this.affectedPlayer = affectedPlayer;
        this.effectTool = effectTool;
        this.durationMillis = durationMillis;
    }

    /**
     * Gets the player who used the tool (the actor).
     *
     * @return the actor player
     */
    public @NotNull Player getActorPlayer() {
        return player;
    }

    /**
     * Gets the player who is affected by the tool effect.
     *
     * @return the affected player
     */
    public @NotNull Player getAffectedPlayer() {
        return affectedPlayer;
    }

    /**
     * Gets the effect tool that was used.
     *
     * @return the effect tool
     */
    public @NotNull PlayerEffectTool<?> getEffectTool() {
        return effectTool;
    }

    /**
     * Gets the duration of the effect in milliseconds.
     *
     * @return the effect duration in milliseconds
     */
    public long getDurationMillis() {
        return durationMillis;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

