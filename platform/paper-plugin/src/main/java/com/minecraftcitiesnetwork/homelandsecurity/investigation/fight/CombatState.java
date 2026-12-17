package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import org.bukkit.Server;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Whether a player is presently in a fight with somebody, for the decisions that must not be made
 * mid-fight.
 * <p>
 * Read off the same open fight the engine would route their next hit into, so "in combat" means
 * exactly what the investigation engine already believes: a fight that has seen a hit inside the
 * configured inactivity window, and is not yet stale. Nothing new is tracked and no second timer
 * can drift from the first.
 *
 * <h2>Only hits between people count</h2>
 * A fight is opened by any damage at all, a fall and a zombie included, because the engine needs
 * the record either way. Those are not combat for this purpose - locking a player out of a choice
 * for two minutes because they misjudged a ledge would be a bug, not a safeguard - so a fight only
 * counts here when it holds a hit that a player dealt and this player was part of.
 */
public final class CombatState {

    private CombatState() {}

    /**
     * Whether this player is in a fight with another person right now.
     *
     * @param fightManager the live fight registry
     * @param limits       how long a fight stays open and how far a hit may be from it, asked at each call
     * @param server       used to tell a player attacker from a mob one
     * @param playerId     the player asking, or being asked about
     */
    public static boolean isInCombat(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull Server server,
            @NotNull UUID playerId) {

        return FightRouting.findOpenFightForParticipant(fightManager, limits, playerId)
                .map(fight -> fold(fight, server, playerId).fighting())
                .orElse(false);
    }

    /**
     * Who this player is fighting, and when the fight last saw a blow.
     *
     * @param opponents             the people on the other side of each hit that holds this player in
     *                              combat, from after their own last death; a pet's hit names its owner
     * @param lastActivityAtEpochMs when the open fight last saw a hit
     */
    public record Fighting(@NotNull Set<UUID> opponents, long lastActivityAtEpochMs) {}

    /**
     * Who this player is fighting right now, for what shows them a fight. Empty when {@link #isInCombat}
     * is false. Somebody who logged out is still on the other side: the fight holds them in combat.
     *
     * @param fightManager the live fight registry
     * @param limits       how long a fight stays open, asked at each call
     * @param server       tells a player from a creature
     * @param playerId     the player asked about
     */
    public static @NotNull Optional<Fighting> fighting(
            @NotNull FightManager fightManager,
            @NotNull Supplier<FightLimits> limits,
            @NotNull Server server,
            @NotNull UUID playerId) {

        return FightRouting.findOpenFightForParticipant(fightManager, limits, playerId).flatMap(fight -> {
            Fold fold = fold(fight, server, playerId);
            return fold.fighting() && !fold.opponents().isEmpty()
                    ? Optional.of(new Fighting(Set.copyOf(fold.opponents()), fight.lastActivityAtEpochMs()))
                    : Optional.<Fighting>empty();
        });
    }

    /** What the hits of a fight say about one player: whether they are in combat, and with whom. */
    private record Fold(boolean fighting, @NotNull Set<UUID> opponents) {}

    private static @NotNull Fold fold(@NotNull FightDto fight, @NotNull Server server, @NotNull UUID playerId) {
        // From after their own death in it. A killing that opens no case - a duel, a consented one -
        // leaves the fight open, and whoever died in it was held in combat for as long as anybody
        // kept it going: somebody killed under consent could not withdraw it once they were back.
        // And of the life they are in now, on their side of each hit: a burn somebody lit before they
        // died holds the player burning, not its lighter back in a life of their own.
        // A live fight is told of every death of a player in it, their own TNT's included; one read
        // back knows only the deaths its hits hold.
        OptionalInt held = fight instanceof FightDtoImp live ? live.presentLifeOf(playerId) : OptionalInt.empty();
        OptionalInt present = held.isPresent() ? held : HitLives.present(fight.attacks(), playerId);
        List<AttackDto> attacks = List.copyOf(fight.attacks());
        Map<LifeOf, Integer> killedAt = killingBlows(attacks);
        boolean fighting = false;
        Set<UUID> opponents = new HashSet<>();
        for (int index = 0; index < attacks.size(); index++) {
            AttackDto attack = attacks.get(index);
            if (attack.wasLethal() && attack.wasHit() && playerId.equals(attack.victimUniqueIdentifier())) {
                fighting = false;
                opponents.clear();
            } else if (isBetweenPeople(attack, server, playerId, present) && !onAPlayerSinceDead(fight, attack, playerId)
                    && !byAPlayerBeforeTheyDied(fight, attack, index, killedAt, playerId)) {
                fighting = true;
                otherSide(attack, playerId).ifPresent(opponents::add);
            }
        }
        return new Fold(fighting, opponents);
    }

    /** One life of one player. */
    private record LifeOf(@NotNull UUID player, int life) {}

    /** Where in the fight's hits each life it holds the killing blow of ended. */
    private static @NotNull Map<LifeOf, Integer> killingBlows(@NotNull List<AttackDto> attacks) {
        Map<LifeOf, Integer> killedAt = new HashMap<>();
        for (int index = 0; index < attacks.size(); index++) {
            AttackDto attack = attacks.get(index);
            if (attack.wasLethal() && attack.wasHit() && attack.victimUniqueIdentifier().equals(attack.answeringVictim())
                    && attack.victimSideLife().isPresent()) {
                killedAt.put(new LifeOf(attack.answeringVictim(), attack.victimSideLife().getAsInt()), index);
            }
        }
        return killedAt;
    }

    /**
     * Whether this player dealt the hit on another player in a life that has since ended. Your blows
     * on somebody who has died hold you in nothing: the fight with them is over, and they are told so.
     * A fight goes on after a death that leaves somebody still able to step in for the dead player, so
     * without this their killer stayed in a fight with nobody. Harm a dead player left behind, and a
     * blow on a dead owner's pet, still hold whoever they land on and whoever struck the pet.
     */
    private static boolean onAPlayerSinceDead(@NotNull FightDto fight, @NotNull AttackDto attack, @NotNull UUID playerId) {
        UUID struck = attack.victimUniqueIdentifier();
        if (!attack.answeringAttacker().equals(Optional.of(playerId)) || !struck.equals(attack.answeringVictim())
                || attack.victimSideLife().isEmpty() || !(fight instanceof FightDtoImp live)) {
            return false;
        }
        OptionalInt theirs = live.presentLifeOf(struck);
        return theirs.isPresent() && attack.victimSideLife().getAsInt() < theirs.getAsInt();
    }

    /**
     * Whether a player who has since died dealt this hit on this player before their death. Their
     * fight with somebody who has died is over, both ways: the survivor is told so, and the blows the
     * dead player dealt while alive hold them in nothing. Harm the dead player left behind - a burn,
     * an arrow, their pet's bite - still holds them. Where the fight holds the blow that killed them,
     * a hit before it in the fight was dealt before the death and one after it was left behind; for a
     * death somewhere else, only a hit in an earlier second than the death was surely dealt before it.
     */
    private static boolean byAPlayerBeforeTheyDied(@NotNull FightDto fight, @NotNull AttackDto attack, int index,
                                                   @NotNull Map<LifeOf, Integer> killedAt, @NotNull UUID playerId) {
        Optional<UUID> attacker = attack.answeringAttacker();
        if (attacker.isEmpty() || attacker.get().equals(playerId) || !attack.answeringVictim().equals(playerId)
                || attack.attackerLife().isEmpty() || !(fight instanceof FightDtoImp live)) {
            return false;
        }
        int life = attack.attackerLife().getAsInt();
        OptionalInt theirs = live.presentLifeOf(attacker.get());
        if (theirs.isEmpty() || life >= theirs.getAsInt()) {
            return false;
        }
        Integer killingBlow = killedAt.get(new LifeOf(attacker.get(), life));
        if (killingBlow != null) {
            return index < killingBlow;
        }
        OptionalLong ended = live.lifeEndedAt(attacker.get(), life);
        return ended.isPresent()
                && Math.floorDiv(attack.timestamp().toEpochMilliUtc(), 1_000L) < Math.floorDiv(ended.getAsLong(), 1_000L);
    }

    /** Whoever answers on the side of the hit this player is not on. */
    private static @NotNull Optional<UUID> otherSide(@NotNull AttackDto attack, @NotNull UUID playerId) {
        Optional<UUID> attacker = attack.answeringAttacker();
        if (attacker.isEmpty()) {
            return Optional.empty();
        }
        UUID other = attacker.get().equals(playerId) ? attack.answeringVictim() : attacker.get();
        return other.equals(playerId) ? Optional.empty() : Optional.of(other);
    }

    /**
     * Whether one hit was a person hitting a person, with this player on one end of it.
     * <p>
     * A pet's hit is its owner's, and a hit on a pet is a hit on its owner. An attacker is taken for
     * a player when the server has one online under that id, so a wolf whose owner has logged out
     * is a creature like any other. A killer who
     * logged out is not held against the victim: their fight goes stale on its own within the
     * inactivity window, and until then nobody is left to fight.
     */
    private static boolean isBetweenPeople(
            @NotNull AttackDto attack,
            @NotNull Server server,
            @NotNull UUID playerId,
            @NotNull OptionalInt present) {

        // Read off who answers, as blame and self-defence are: somebody whose wolf is fighting is
        // fighting, and so is somebody whose wolf is being hit. Lawful or not: a duel is a fight.
        return attack.answeringAttacker()
                .map(attacker -> isBetweenPeople(attack, attacker, server, playerId, present))
                .orElse(false);
    }

    private static boolean isBetweenPeople(
            @NotNull AttackDto attack,
            @NotNull UUID attacker,
            @NotNull Server server,
            @NotNull UUID playerId,
            @NotNull OptionalInt present) {
        // Only on the side of the hit that is of the life they are in now. Harm somebody left
        // behind when they died - a burn they lit, an arrow in flight - holds the one it lands on and
        // not them, back in a life of their own. But a pet does not die with its owner: its fight goes
        // on while they are dead, for the life that ended - its bites, the blows on it - and holds
        // them once they are back.
        boolean involvesPlayer = attacker.equals(playerId) && isOfLife(attack.attackerLife(), present)
                || attack.answeringVictim().equals(playerId) && isOfLife(attack.victimSideLife(), present)
                || isTheirPetsFightGoingOn(attack, playerId, present);

        // Their own swing counts without a lookup - they are plainly a player, and plainly fighting.
        boolean dealtByPerson = attacker.equals(playerId) || server.getPlayer(attacker) != null;

        return involvesPlayer && dealtByPerson;
    }

    /**
     * Whether a hit is their pet's, by it or on it, of the life before the one they are in: their
     * pet's fight that went on while they were dead. Read only after their death, as every hit here
     * is.
     */
    private static boolean isTheirPetsFightGoingOn(@NotNull AttackDto attack, @NotNull UUID playerId, @NotNull OptionalInt present) {
        return present.isPresent() && HitLives.isAPetHitOf(attack, playerId)
                && HitLives.of(attack, playerId).orElse(-1) == present.getAsInt() - 1;
    }

    /** Whether a side's life is the one the player is in now, or one of the two is not known. */
    private static boolean isOfLife(@NotNull OptionalInt life, @NotNull OptionalInt present) {
        return life.isEmpty() || present.isEmpty() || life.getAsInt() == present.getAsInt();
    }
}
