package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Objects;

/**
 * A player died where killing is a crime, and the fight they died in has been closed with the
 * killing blow marked.
 * <p>
 * Fired by the death listener and nothing else, from inside the death event. Whatever needs to judge
 * the killing - who dealt the blow, whether they were defending - reads it here rather than from a
 * death handler of its own, whose place in the handler order would decide whether the blow had been
 * marked yet. It names who the kill counts for too, so no listener picks its own.
 * <p>
 * More than one player, when more than one answers for it. Whoever the case names did a fair share
 * of the killing, and a kill that counted for one of them alone let the rest of a gang kill the
 * same player again and again without any of it counting.
 * <p>
 * Internal, and carries the rule the killing is judged by: attribution is server policy, and is
 * deliberately not published in {@code api/}.
 */
public class PlayerKilledEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player victim;
    private final @Nullable Player killer;
    private final @NotNull List<Player> killers;
    private final @NotNull FightDto fight;
    private final @NotNull AttributionRule rule;

    /**
     * @param victim the player who died
     * @param killer  the player who dealt the killing blow
     * @param killers every player online the kill counts for: the killer, and anyone else who did
     *                a fair share of the damage
     * @param fight   the fight their death closed, killing blow marked
     * @param rule    the rule the death is being judged by
     */
    public PlayerKilledEvent(
            @NotNull Player victim,
            @NotNull Player killer,
            @NotNull Collection<Player> killers,
            @NotNull FightDto fight,
            @NotNull AttributionRule rule) {
        this.victim = Objects.requireNonNull(victim, "victim");
        this.killer = Objects.requireNonNull(killer, "killer");
        this.killers = List.copyOf(Objects.requireNonNull(killers, "killers"));
        this.fight = Objects.requireNonNull(fight, "fight");
        this.rule = Objects.requireNonNull(rule, "rule");
    }

    /**
     * A killing where no player dealt the blow, or whoever did has logged out.
     *
     * @param victim  the player who died
     * @param killers every player online the kill counts for
     * @param fight   the fight their death closed, killing blow marked
     * @param rule    the rule the death is being judged by
     */
    public PlayerKilledEvent(
            @NotNull Player victim,
            @NotNull Collection<Player> killers,
            @NotNull FightDto fight,
            @NotNull AttributionRule rule) {
        this.victim = Objects.requireNonNull(victim, "victim");
        this.killer = null;
        this.killers = List.copyOf(Objects.requireNonNull(killers, "killers"));
        this.fight = Objects.requireNonNull(fight, "fight");
        this.rule = Objects.requireNonNull(rule, "rule");
    }

    public @NotNull Player victim() {
        return victim;
    }

    /** Whoever dealt the killing blow, or empty when no player did. One player: for what can only name one. */
    public @NotNull Optional<Player> killer() {
        return Optional.ofNullable(killer);
    }

    /** Everyone the kill counts for. What counts kills reads this, not {@link #killer()}. */
    public @NotNull List<Player> killers() {
        return killers;
    }

    public @NotNull FightDto fight() {
        return fight;
    }

    public @NotNull AttributionRule rule() {
        return rule;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
