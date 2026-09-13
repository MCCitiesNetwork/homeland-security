package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A player died where killing is a crime, and the fight they died in has been closed with the
 * killing blow marked.
 * <p>
 * Fired by the death listener and nothing else, from inside the death event. Whatever needs to judge
 * the killing - who dealt the blow, whether they were defending - reads it here rather than from a
 * death handler of its own, whose place in the handler order would decide whether the blow had been
 * marked yet. It names the killer too, so no listener picks its own.
 * <p>
 * Internal, and carries the rule the killing is judged by: attribution is server policy, and is
 * deliberately not published in {@code api/}.
 */
public class PlayerKilledEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player victim;
    private final @Nullable Player killer;
    private final @NotNull FightDto fight;
    private final @NotNull AttributionRule rule;

    /**
     * @param victim the player who died
     * @param killer the player credited with the kill, or null when no player was
     * @param fight  the fight their death closed, killing blow marked
     * @param rule   the rule the death is being judged by
     */
    public PlayerKilledEvent(
            @NotNull Player victim,
            @Nullable Player killer,
            @NotNull FightDto fight,
            @NotNull AttributionRule rule) {
        this.victim = Objects.requireNonNull(victim, "victim");
        this.killer = killer;
        this.fight = Objects.requireNonNull(fight, "fight");
        this.rule = Objects.requireNonNull(rule, "rule");
    }

    public @NotNull Player getVictim() {
        return victim;
    }

    public @Nullable Player getKiller() {
        return killer;
    }

    public @NotNull FightDto getFight() {
        return fight;
    }

    public @NotNull AttributionRule getRule() {
        return rule;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
